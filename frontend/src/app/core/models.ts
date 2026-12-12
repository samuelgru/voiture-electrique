export type Lieu = 'MAISON' | 'AUTRE';

/** Lieu de recharge créé par l'utilisateur, avec son prix du kWh. */
export interface LieuPerso {
  id?: number;
  nom: string;
  prixKwh: number;
}

export interface RechargeRequest {
  lieu: Lieu;
  /** Obligatoire quand le lieu est AUTRE. */
  lieuPersoId: number | null;
  debut: string;
  fin: string;
  pctDebut: number | null;
  pctFin: number | null;
  kwh: number;
  commentaire: string | null;
}

export interface Recharge extends RechargeRequest {
  id: number;
  lieuNom: string | null;
  pctCharge: number | null;
  nbHeures: number;
  heuresHc: number;
  heuresHp: number;
  puissanceKw: number;
  coutHc: number;
  coutHp: number;
  coutTotal: number;
}

export interface Tarif {
  id?: number;
  dateEffet: string;
  prixHc: number;
  prixHp: number;
  /** MANUEL (saisi) ou AUTO (relevé des tarifs réglementés de la CRE) */
  source?: 'MANUEL' | 'AUTO';
  heureDebutHc: string;
  heureFinHc: string;
}

export interface PrixEssence {
  id?: number;
  dateEffet: string;
  prixLitre: number;
  /** MANUEL (saisi) ou AUTO (relevé mensuel automatique) */
  source?: 'MANUEL' | 'AUTO';
}

export interface ReleveKm {
  id?: number;
  dateReleve: string;
  kilometrage: number;
}

/** Un véhicule suivi : son identité, son contrat (facultatif) et ses réglages de comparaison avec l'essence. */
export interface Vehicule {
  id?: number;
  nom: string;
  /** Numéro de série (17 caractères), absent pour un non-administrateur. Sert aux relevés automatiques MyRenault. */
  vin: string | null;
  /** Début du suivi (début du contrat de location, ou achat du véhicule). */
  contratDebut: string;
  /** Contrat facultatif : durée et kilométrage vont ensemble. */
  contratDureeAns: number | null;
  contratKm: number | null;
  kmDebut: number;
  /** Seulement avec un forfait kilométrique. */
  penaliteParKm: number | null;
  consoEssenceL100: number;
}

export interface Mois {
  mois: string;
  enCours: boolean;
  /** Mois postérieur à la fin du contrat : le véhicule est conservé, plus de forfait kilométrique. */
  horsContrat: boolean;
  kmDebut: number | null;
  kmMensuel: number | null;
  resteAFaire: number | null;
  kmParJour: number | null;
  kwh: number;
  cout: number;
  nbRecharges: number;
  prixEssence: number | null;
  coutEssence: number | null;
  gain: number | null;
}

export interface Synthese {
  contratDebut: string;
  /** Forfait kilométrique renseigné (kilométrage et durée). */
  contratDefini: boolean;
  /** Date du jour postérieure à la fin du contrat. */
  contratTermine: boolean;
  contratFin: string | null;
  contratDureeAns: number | null;
  contratKm: number | null;
  kmParAn: number | null;
  kmParMois: number | null;
  kmParJour: number | null;
  kmDebut: number;
  kmActuel: number | null;
  dateKmActuel: string | null;
  kmParcourus: number | null;
  nbMois: number;
  ecartContratMoisPrecedent: number | null;
  ecartContratMois: number | null;
  penaliteParKm: number | null;
  penalite: number | null;
  kmProjetesFinContrat: number | null;
  ecartProjeteFinContrat: number | null;
  kwhTotal: number;
  coutElectricite: number;
  coutAu100km: number | null;
  kwhAu100km: number | null;
  consoEssenceL100: number;
  prixLitreEssence: number | null;
  prixEssenceAu100km: number | null;
  coutEssence: number;
  gainTotal: number;
  gainParMois: number | null;
  mois: Mois[];
}

export interface LigneConsolidation {
  vehiculeId: number;
  nom: string;
  debutSuivi: string;
  kmParcourus: number | null;
  kwh: number;
  coutElectricite: number;
  coutAu100km: number | null;
  coutEssence: number;
  gain: number;
  contratDefini: boolean;
  contratTermine: boolean;
  /** Km en trop (positif) sur les mois clos du contrat ; propre à chaque véhicule, jamais additionné. */
  ecartContrat: number | null;
  penalite: number | null;
}

export interface Consolidation {
  vehicules: LigneConsolidation[];
  total: {
    kmParcourus: number;
    kwh: number;
    coutElectricite: number;
    coutAu100km: number | null;
    coutEssence: number;
    gain: number;
  };
  mois: string[];
  series: { vehiculeId: number; nom: string; couts: number[] }[];
}

export interface ImportResult {
  recharges: number;
  tarifs: number;
  releves: number;
  parametres: boolean;
  avertissements: string[];
}

export type SourceSynchro = 'TARIFS' | 'ESSENCE' | 'KILOMETRAGE' | 'RECHARGES';

export interface StatutSynchro {
  source: SourceSynchro;
  /** false si la récupération automatique est désactivée côté serveur */
  actif: boolean;
  derniereExecution: string | null;
  succes: boolean | null;
  message: string | null;
}
