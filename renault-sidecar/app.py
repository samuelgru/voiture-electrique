"""Passerelle en lecture seule vers l'API MyRenault (renault-api).

Le backend Spring n'interroge que ce service (réseau Docker interne, aucun port publié).
Les identifiants Renault ne sont lus que dans l'environnement de ce conteneur.
"""
import os
from datetime import datetime, timedelta, timezone

import aiohttp
from fastapi import FastAPI, HTTPException, Query
from renault_api.renault_client import RenaultClient

EMAIL = os.environ.get("RENAULT_EMAIL", "")
PASSWORD = os.environ.get("RENAULT_PASSWORD", "")
LOCALE = os.environ.get("RENAULT_LOCALE", "fr_FR")
VIN = os.environ.get("RENAULT_VIN", "")

app = FastAPI(title="renault-sidecar")

_state: dict = {}


async def _vehicle():
    """Connexion paresseuse ; la session est réutilisée entre les appels."""
    if "vehicle" in _state:
        return _state["vehicle"]
    if not EMAIL or not PASSWORD:
        raise HTTPException(503, "RENAULT_EMAIL / RENAULT_PASSWORD non configurés")
    web = aiohttp.ClientSession()
    try:
        client = RenaultClient(websession=web, locale=LOCALE)
        await client.session.login(EMAIL, PASSWORD)
        person = await client.get_person()
        account_id = next(
            (a.accountId for a in person.accounts if a.accountType == "MYRENAULT"), None
        )
        if account_id is None:
            raise HTTPException(502, "Aucun compte MYRENAULT trouvé")
        account = await client.get_api_account(account_id)
        vin = VIN
        if not vin:
            vehicles = (await account.get_vehicles()).vehicleLinks or []
            if len(vehicles) != 1:
                raise HTTPException(
                    502, f"{len(vehicles)} véhicules sur le compte : renseigner RENAULT_VIN"
                )
            vin = vehicles[0].vin
        _state["web"] = web
        _state["vehicle"] = await account.get_api_vehicle(vin)
        return _state["vehicle"]
    except Exception:
        await web.close()
        raise


async def _reset():
    web = _state.pop("web", None)
    _state.pop("vehicle", None)
    if web is not None:
        await web.close()


@app.get("/health")
async def health():
    return {"status": "ok"}


@app.get("/mileage")
async def mileage():
    try:
        cockpit = await (await _vehicle()).get_cockpit()
    except HTTPException:
        raise
    except Exception as e:  # jeton expiré, API Renault modifiée…
        await _reset()
        raise HTTPException(502, f"Erreur API Renault : {type(e).__name__}") from e
    if cockpit.totalMileage is None:
        raise HTTPException(502, "Kilométrage indisponible")
    return {"km": cockpit.totalMileage}


@app.get("/charges")
async def charges(days: int = Query(30, ge=1, le=365)):
    end = datetime.now(timezone.utc)
    start = end - timedelta(days=days)
    try:
        data = await (await _vehicle()).get_charges(start, end)
    except HTTPException:
        raise
    except Exception as e:
        await _reset()
        raise HTTPException(502, f"Erreur API Renault : {type(e).__name__}") from e
    out = []
    for c in (data.raw_data or {}).get("charges", []):
        # Seules les recharges terminées sont exploitables (début, fin, énergie).
        if c.get("chargeStartDate") and c.get("chargeEndDate"):
            out.append(
                {
                    "start": c["chargeStartDate"],
                    "end": c["chargeEndDate"],
                    "kwh": c.get("chargeEnergyRecovered"),
                    "power": c.get("chargePower"),
                    "start_level": c.get("chargeStartBatteryLevel"),
                    "end_level": c.get("chargeEndBatteryLevel"),
                }
            )
    return {"charges": out}
