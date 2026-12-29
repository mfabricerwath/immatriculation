package com.inss.immatriculation.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
public class PrsEmployeurDto {

    // ===== Champs existants (Travailleur) =====
    private Long empSequence;
    private Long empAffiliation;
    private String empNom;
    private String empAbrev;
    private String empVille;
    private String empTelephone;
    private String empEtat;

    // ===== Nouveaux champs pour l'édition (Employeur) =====
    private String empPrenom;
    private LocalDate empDtDemande;
    private LocalDate empDtReception;
    private String empAssurance;
    private String empIndExempte;
    private String empNatJuridique;
    private String empAgence;
    private String empProvince;
    private String empCommune;
    private String empColline;
    private LocalDate empDtPremierEm;
    private LocalDate empDtCreeEntr;
    private LocalDate empDtNaissance;
    private Long empNbreTravaill;
    private String empCodeFiscal;
    private String empRegCommerce;
    private String empFrequencePaie;
    private String empImpressionPr;
    private Long empAffilPrecedent;
    private String empCompte;

    // Adresse / contact
    private String empRue;
    private String empLocalite;
    private String empEmail;
    private String empContacte;
    private String empQualiteC;
    private String empTelephoneC;
    private String empFax;                 // ← renommé (camelCase)
    private String empCodePostal;          // ← renommé
    private String empPays;                // ← renommé

    // Décision / paiement
    private LocalDate empDtEffet;          // ← renommé
    private LocalDate empDtDecision;       // ← renommé
    private String empDecision;            // ← renommé
    private String empRaison;              // ← renommé
    private String empBanque;              // ← renommé
    private BigDecimal empMontantArie;     // ← renommé
    private BigDecimal empMontantPaye;     // ← renommé
    private BigDecimal empMontantRest;     // ← renommé
    private String empBanqueArieres;       // ← renommé
    private LocalDate empDatePaiement;     // ← renommé

    // Audit
    private LocalDateTime empDtCreee;      // ← renommé
    private String empUtilCreee;           // ← renommé
    private LocalDateTime empDtModifiee;   // ← renommé
    private String empUtilModifie;         // ← renommé

    // Sous-collections
    private List<SecteurDto> secteurs = new ArrayList<>();
    private List<ActiviteDto> activites = new ArrayList<>();
    private List<SituationDto> situations = new ArrayList<>();

    // =====================================================================
    // CONSTRUCTEUR EXISTANT — NE PAS MODIFIER (utilisé par Travailleur)
    // =====================================================================
    public PrsEmployeurDto(Long empSequence, Long empAffiliation, String empNom, String empAbrev,
                           String empVille, String empTelephone, String empEtat) {
        this.empSequence = empSequence;
        this.empAffiliation = empAffiliation;
        this.empNom = empNom;
        this.empAbrev = empAbrev;
        this.empVille = empVille;
        this.empTelephone = empTelephone;
        this.empEtat = empEtat;
    }

    // =====================================================================
    // Sous-DTOs alignés sur vos clés composites
    // =====================================================================

    /**
     * Secteur : clé = (esecSecteur, esecEmpSequence)
     * → pas de esecSequence
     */
    @Data
    @NoArgsConstructor
    public static class SecteurDto {
        private String esecSecteur;

        public SecteurDto(String esecSecteur) {
            this.esecSecteur = esecSecteur;
        }
    }

    /**
     * Activité : clé = (eactActivite, eactDtDebut, eactEmpSequence)
     * → pas de eactSequence
     */
    @Data
    @NoArgsConstructor
    public static class ActiviteDto {
        private String eactActivite;
        private LocalDate eactDtDebut;
        private LocalDate eactDtFin;

        public ActiviteDto(String eactActivite, LocalDate eactDtDebut, LocalDate eactDtFin) {
            this.eactActivite = eactActivite;
            this.eactDtDebut = eactDtDebut;
            this.eactDtFin = eactDtFin;
        }
    }

    /**
     * Situation : clé = (esitOperation, esitDtLettre, esitEmpSequence)
     * → pas de esitSequence
     */
    @Data
    @NoArgsConstructor
    public static class SituationDto {
        private String esitOperation;
        private LocalDate esitDtLettre;
        private LocalDate esitDtEffet;
        private String esitRaison;

        public SituationDto(String esitOperation, LocalDate esitDtLettre,
                            LocalDate esitDtEffet, String esitRaison) {
            this.esitOperation = esitOperation;
            this.esitDtLettre = esitDtLettre;
            this.esitDtEffet = esitDtEffet;
            this.esitRaison = esitRaison;
        }
    }
}