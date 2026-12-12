"""Passerelle en lecture seule vers l'API MyRenault (renault-api).

Le backend Spring n'interroge que ce service (réseau Docker interne, aucun port publié).
Les identifiants Renault ne sont lus que dans l'environnement de ce conteneur.

Un seul compte MyRenault, plusieurs véhicules : GET /vehicles les liste, et /mileage et /charges prennent
le VIN en paramètre. RENAULT_VIN (facultatif, plusieurs VIN séparés par des virgules) restreint les véhicules
exposés ; sans paramètre vin, le véhicule est celui du compte s'il n'y en a qu'un.
"""
import os
from datetime import datetime, timedelta, timezone

import aiohttp
from fastapi import FastAPI, HTTPException, Query
from renault_api.renault_client import RenaultClient

EMAIL = os.environ.get("RENAULT_EMAIL", "")
PASSWORD = os.environ.get("RENAULT_PASSWORD", "")
LOCALE = os.environ.get("RENAULT_LOCALE", "fr_FR")
VIN_AUTORISES = [v.strip().upper() for v in os.environ.get("RENAULT_VIN", "").split(",") if v.strip()]

app = FastAPI(title="renault-sidecar")

_state: dict = {}


async def _compte():
    """Connexion paresseuse ; la session est réutilisée entre les appels."""
    if "account" in _state:
        return _state["account"]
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
        _state["account"] = await client.get_api_account(account_id)
        _state["web"] = web
        return _state["account"]
    except Exception:
        await web.close()
        raise


async def _liens() -> list:
    """Véhicules du compte, limités à RENAULT_VIN s'il est renseigné."""
    liens = (await (await _compte()).get_vehicles()).vehicleLinks or []
    if VIN_AUTORISES:
        liens = [l for l in liens if (l.vin or "").upper() in VIN_AUTORISES]
    return liens


async def _vehicule(vin: str | None):
    """Véhicule demandé (mis en cache) ; sans VIN, le seul véhicule du compte."""
    liens = await _liens()
    if not vin:
        if len(liens) != 1:
            raise HTTPException(400, f"{len(liens)} véhicules sur le compte : préciser le paramètre vin")
        vin = liens[0].vin
    vin = vin.upper()
    if vin not in [(l.vin or "").upper() for l in liens]:
        raise HTTPException(404, "VIN inconnu sur ce compte")
    cache = _state.setdefault("vehicules", {})
    if vin not in cache:
        cache[vin] = await (await _compte()).get_api_vehicle(vin)
    return cache[vin]


async def _reset():
    web = _state.pop("web", None)
    _state.pop("account", None)
    _state.pop("vehicules", None)
    if web is not None:
        await web.close()


def _modele(lien) -> str | None:
    """Libellé du modèle quand l'API le fournit (champs facultatifs selon le véhicule)."""
    details = getattr(lien, "vehicleDetails", None)
    model = getattr(details, "model", None)
    return getattr(model, "label", None)


@app.get("/health")
async def health():
    return {"status": "ok"}


@app.get("/vehicles")
async def vehicles():
    try:
        liens = await _liens()
    except HTTPException:
        raise
    except Exception as e:
        await _reset()
        raise HTTPException(502, f"Erreur API Renault : {type(e).__name__}") from e
    return {
        "vehicles": [
            {"vin": l.vin, "brand": getattr(l, "brand", None), "model": _modele(l)} for l in liens if l.vin
        ]
    }


@app.get("/mileage")
async def mileage(vin: str | None = Query(None, min_length=17, max_length=17)):
    try:
        cockpit = await (await _vehicule(vin)).get_cockpit()
    except HTTPException:
        raise
    except Exception as e:  # jeton expiré, API Renault modifiée…
        await _reset()
        raise HTTPException(502, f"Erreur API Renault : {type(e).__name__}") from e
    if cockpit.totalMileage is None:
        raise HTTPException(502, "Kilométrage indisponible")
    return {"km": cockpit.totalMileage}


@app.get("/charges")
async def charges(
    days: int = Query(30, ge=1, le=365),
    vin: str | None = Query(None, min_length=17, max_length=17),
):
    end = datetime.now(timezone.utc)
    start = end - timedelta(days=days)
    try:
        data = await (await _vehicule(vin)).get_charges(start, end)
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
