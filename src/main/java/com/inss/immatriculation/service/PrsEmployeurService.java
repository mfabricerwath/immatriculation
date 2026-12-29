package com.inss.immatriculation.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.springframework.data.rest.webmvc.ResourceNotFoundException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inss.immatriculation.dto.PrsEmployeurDto;
import com.inss.immatriculation.pojo.PrsEmpActivite;
import com.inss.immatriculation.pojo.PrsEmpActiviteId;
import com.inss.immatriculation.pojo.PrsEmpHistorique;
import com.inss.immatriculation.pojo.PrsEmpSecteur;
import com.inss.immatriculation.pojo.PrsEmpSecteurId;
import com.inss.immatriculation.pojo.PrsEmpSituation;
import com.inss.immatriculation.pojo.PrsEmpSituationId;
import com.inss.immatriculation.pojo.PrsEmployeur;
import com.inss.immatriculation.repository.PrsDocumentRepository;
import com.inss.immatriculation.repository.PrsEmpActiviteRepository;
import com.inss.immatriculation.repository.PrsEmpHistoriqueRepository;
import com.inss.immatriculation.repository.PrsEmpSecteurRepository;
import com.inss.immatriculation.repository.PrsEmpSituationRepository;
import com.inss.immatriculation.repository.PrsEmpSousSecteurRepository;
import com.inss.immatriculation.repository.PrsEmployeurRepository;

@Service
public class PrsEmployeurService {

    private final PrsEmployeurRepository employeurRepo;
    private final PrsEmpHistoriqueRepository histRepo;
    private final PrsEmpActiviteRepository activiteRepo;
    private final PrsEmpSituationRepository situationRepo;
    private final PrsEmpSecteurRepository secteurRepo;
    private final PrsDocumentRepository documentRepo;
    private final JdbcTemplate jdbcTemplate;

    public PrsEmployeurService(PrsEmployeurRepository employeurRepo,
                               PrsEmpHistoriqueRepository histRepo,
                               PrsEmpActiviteRepository activiteRepo,
                               PrsEmpSituationRepository situationRepo,
                               PrsEmpSecteurRepository secteurRepo,
                               PrsEmpSousSecteurRepository sousSecteurRepo,
                               PrsDocumentRepository documentRepo,
                               JdbcTemplate jdbcTemplate) {
        this.employeurRepo = employeurRepo;
        this.histRepo = histRepo;
        this.activiteRepo = activiteRepo;
        this.situationRepo = situationRepo;
        this.secteurRepo = secteurRepo;
        this.documentRepo = documentRepo;
        this.jdbcTemplate = jdbcTemplate;
    }

    // ==========================================
    // MÉTHODES CRUD DE BASE (inchangées)
    // ==========================================

    public List<PrsEmployeur> findAll() {
        return employeurRepo.findAll();
    }

    public Optional<PrsEmployeur> findById(Long id) {
        return employeurRepo.findById(id);
    }

    @Transactional
    public PrsEmployeur save(PrsEmployeur employeur) {
        // --- 1. RÈGLES MÉTIER ---
        if (employeur.getEmpNom() != null && employeur.getEmpDtNaissance() != null) {
            Long count = employeurRepo.countByEmpNomAndEmpDtNaissance(
                    employeur.getEmpNom(), employeur.getEmpDtNaissance());
            if (count > 0) {
                throw new RuntimeException("PRS-000007: Un employeur avec ce nom et cette date de naissance existe déjà.");
            }
        }

        if ("N".equals(employeur.getEmpAssurance())) {
            if (employeur.getEmpNbreTravaill() == null || employeur.getEmpNbreTravaill() < 1) {
                throw new RuntimeException("PRS-000008: Le nombre de travailleurs doit être supérieur à 0.");
            }
        }

        // --- 2. AFFILIATION & DATE EMPLOYEUR ---
        if (employeur.getEmpAffiliation() == null) {
            Long nouvelleAffiliation = jdbcTemplate.queryForObject(
                    "SELECT nextval('seq_prs_affiliation')", Long.class);
            employeur.setEmpAffiliation(nouvelleAffiliation);
        }

        if (employeur.getEmpSequence() == null) {
            employeur.setEmpDtCreee(LocalDateTime.now());
            employeur.setEmpUtilCreee(currentUser());
        }

        // --- 3. DÉTACHEMENT TEMPORAIRE ---
        List<PrsEmpActivite> activites = employeur.getActivites();
        List<PrsEmpSecteur> secteurs = employeur.getSecteurs();
        List<PrsEmpSituation> situations = employeur.getSituations();

        employeur.setActivites(null);
        employeur.setSecteurs(null);
        employeur.setSituations(null);

        // --- 4. SAUVEGARDE EMPLOYEUR ---
        PrsEmployeur savedEmployeur = employeurRepo.saveAndFlush(employeur);

        // --- 5. RÉATTACHEMENT ---

        // A. Activités
        if (activites != null && !activites.isEmpty()) {
            activites.forEach(a -> {
                a.setEmployeur(savedEmployeur);
                if (a.getId() == null) a.setId(new PrsEmpActiviteId());
                a.getId().setEactEmpSequence(savedEmployeur.getEmpSequence());
                a.setEactAffiliation(savedEmployeur.getEmpAffiliation());
                if (a.getEactDtCreee() == null) a.setEactDtCreee(LocalDateTime.now());
                if (a.getEactUtilCree() == null) a.setEactUtilCree(currentUser());
            });
            savedEmployeur.setActivites(activites);
        }

        // B. Secteurs
        if (secteurs != null && !secteurs.isEmpty()) {
            secteurs.forEach(s -> {
                s.setEmployeur(savedEmployeur);
                if (s.getId() == null) s.setId(new PrsEmpSecteurId());
                s.getId().setEsecEmpSequence(savedEmployeur.getEmpSequence());
                s.setEsecAffiliation(savedEmployeur.getEmpAffiliation());
                if (s.getEsecDtCreee() == null) s.setEsecDtCreee(LocalDateTime.now());
                if (s.getEsecUtilCree() == null) s.setEsecUtilCree(currentUser());
            });
            savedEmployeur.setSecteurs(secteurs);
        }

        // C. Situations
        if (situations != null && !situations.isEmpty()) {
            situations.forEach(s -> {
                s.setEmployeur(savedEmployeur);
                if (s.getId() == null) s.setId(new PrsEmpSituationId());

                if (s.getId().getEsitDtLettre() == null) {
                    s.getId().setEsitDtLettre(s.getEsitDtLettre());
                }
                if (s.getId().getEsitOperation() == null) {
                    s.getId().setEsitOperation(s.getEsitOperation());
                }

                s.getId().setEsitEmpSequence(savedEmployeur.getEmpSequence());
                s.setEsitAffiliation(savedEmployeur.getEmpAffiliation());
                if (s.getEsitDtCreee() == null) s.setEsitDtCreee(LocalDateTime.now());
                if (s.getEsitUtilCree() == null) s.setEsitUtilCree(currentUser());
            });
            savedEmployeur.setSituations(situations);
        }

        // --- 6. SAUVEGARDE FINALE ---
        return employeurRepo.save(savedEmployeur);
    }

    @Transactional
    public void delete(Long id) {
        PrsEmployeur employeur = employeurRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Employeur introuvable"));

        if (activiteRepo.existsById_EactEmpSequence(id)) {
            throw new RuntimeException("Suppression impossible : des activités sont liées à cet employeur.");
        }
        if (situationRepo.existsById_EsitEmpSequence(id)) {
            throw new RuntimeException("Suppression impossible : des situations sont liées à cet employeur.");
        }
        if (secteurRepo.existsById_EsecEmpSequence(id)) {
            throw new RuntimeException("Suppression impossible : des secteurs sont liés à cet employeur.");
        }
        if (employeur.getEmpAffiliation() != null
                && documentRepo.existsByDocAffiliation(employeur.getEmpAffiliation())) {
            throw new RuntimeException("Suppression impossible : des documents sont liés à cet employeur.");
        }

        employeurRepo.deleteById(id);
    }

    // ==========================================
    // MISE À JOUR AVEC HISTORIQUE
    // ==========================================

    @Transactional
    public PrsEmployeur update(Long id, PrsEmployeur nouveau) {
        PrsEmployeur ancien = employeurRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Employeur introuvable: " + id));

        // --- RÈGLES MÉTIER (Pre-Update) ---
        if (nouveau.getEmpNom() != null && nouveau.getEmpDtNaissance() != null) {
            Long count = employeurRepo.countByEmpNomAndEmpDtNaissance(
                    nouveau.getEmpNom(), nouveau.getEmpDtNaissance());
            // ⚠️ Corrigé : on exclut l'employeur courant du comptage
            // (count == 1 = lui-même → pas un doublon)
            // Si count > 1 → un autre employeur a le même nom + date de naissance
            if (count > 1) {
                throw new RuntimeException("PRS-000007: Doublon détecté (Nom + Date de naissance).");
            }
        }

        if ("N".equals(nouveau.getEmpAssurance())) {
            if (nouveau.getEmpNbreTravaill() == null || nouveau.getEmpNbreTravaill() < 1) {
                throw new RuntimeException("PRS-000008: Le nombre de travailleurs doit être supérieur à 0.");
            }
        }

        // Si l'affiliation change (rare en modification), on la génère
        if ("A".equals(nouveau.getEmpDecision()) && nouveau.getEmpAffiliation() == null) {
            Long nouvelleAffiliation = jdbcTemplate.queryForObject(
                    "SELECT nextval('seq_prs_affiliation')", Long.class);
            nouveau.setEmpAffiliation(nouvelleAffiliation);
        }

        // --- LOGIQUE D'HISTORIQUE ---
        // ⚠️ IMPORTANT : insertHistorique compare ancien vs nouveau AVANT copierChamps.
        // Grâce à fromDto(ancien, dto) qui fusionne, les champs non modifiés sont égaux
        // → aucune ligne d'historique parasite.
        if ("A".equals(ancien.getEmpDecision())) {
            insertHistorique(ancien, nouveau);
        }

        // --- COPIE DES CHAMPS SIMPLES ---
        copierChamps(ancien, nouveau);

        // --- MERGE DES SOUS-COLLECTIONS (situations) ---
        mergeSituations(ancien, nouveau);
        // mergeSecteurs(ancien, nouveau);   ← à implémenter selon PrsEmpSecteurId
        // mergeActivites(ancien, nouveau);  ← à implémenter selon PrsEmpActiviteId

        // --- AUDIT MODIFICATION ---
        ancien.setEmpDtModifiee(LocalDateTime.now());
        ancien.setEmpUtilModifie(currentUser());

        return employeurRepo.save(ancien);
    }

    // ==========================================
    // ÉDITION PAR AFFILIATION (DTO)
    // ==========================================

    @Transactional(readOnly = true)
    public PrsEmployeurDto findFullByAffiliation(Long affiliation) {
        PrsEmployeur e = employeurRepo.findByEmpAffiliation(affiliation)
            .orElseThrow(() -> new ResourceNotFoundException(
                "Aucun employeur trouvé pour l'affiliation : " + affiliation));
        return toFullDto(e);
    }

    @Transactional
    public PrsEmployeurDto updateByAffiliation(Long affiliation, PrsEmployeurDto dto) {
        PrsEmployeur ancien = employeurRepo.findByEmpAffiliation(affiliation)
            .orElseThrow(() -> new ResourceNotFoundException(
                "Aucun employeur trouvé pour l'affiliation : " + affiliation));

        // Fusion ancien + DTO → nouveau complet, sans perte de données
        PrsEmployeur nouveau = fromDto(ancien, dto);
        nouveau.setEmpSequence(ancien.getEmpSequence());
        nouveau.setEmpAffiliation(ancien.getEmpAffiliation());

        PrsEmployeur saved = update(ancien.getEmpSequence(), nouveau);
        return toFullDto(saved);
    }

    // ==========================================
    // fromDto : FUSION ancien + DTO → entité nouveau
    // ==========================================

    private PrsEmployeur fromDto(PrsEmployeur ancien, PrsEmployeurDto dto) {
        PrsEmployeur e = new PrsEmployeur();

        // 1) On part de l'ancien : les champs non exposés au formulaire
        //    sont recopiés tels quels → historique propre, aucune perte
        copierTout(ancien, e);

        // 2) On écrase UNIQUEMENT les champs réellement envoyés par Angular
        e.setEmpNom(dto.getEmpNom());
        e.setEmpPrenom(dto.getEmpPrenom());
        e.setEmpAbrev(dto.getEmpAbrev());
        e.setEmpDtCreeEntr(dto.getEmpDtCreeEntr());
        e.setEmpDtNaissance(dto.getEmpDtNaissance());
        e.setEmpDtDemande(dto.getEmpDtDemande());
        e.setEmpIndExempte(dto.getEmpIndExempte());
        e.setEmpDtReception(dto.getEmpDtReception());
        e.setEmpAffilPrecedent(dto.getEmpAffilPrecedent());
        e.setEmpNbreTravaill(dto.getEmpNbreTravaill());
        e.setEmpNatJuridique(dto.getEmpNatJuridique());
        e.setEmpAssurance(dto.getEmpAssurance());
        e.setEmpEtat(dto.getEmpEtat());
        e.setEmpDtPremierEm(dto.getEmpDtPremierEm());
        e.setEmpCodeFiscal(dto.getEmpCodeFiscal());
        e.setEmpRegCommerce(dto.getEmpRegCommerce());
        e.setEmpFrequencePaie(dto.getEmpFrequencePaie());
        e.setEmpImpressionPr(dto.getEmpImpressionPr());

        e.setEmpRue(dto.getEmpRue());
        e.setEmpLocalite(dto.getEmpLocalite());
        e.setEmpVille(dto.getEmpVille());
        e.setEmpTelephone(dto.getEmpTelephone());
        e.setEmpEmail(dto.getEmpEmail());
        e.setEmpContacte(dto.getEmpContacte());
        e.setEmpQualiteC(dto.getEmpQualiteC());
        e.setEmpTelephoneC(dto.getEmpTelephoneC());
        e.setEmpProvince(dto.getEmpProvince());
        e.setEmpCommune(dto.getEmpCommune());
        e.setEmpColline(dto.getEmpColline());
        e.setEmpAgence(dto.getEmpAgence());

        // 3) Sous-collections : on construit les entités "nouvelles"
        //    (le merge réel se fera dans update() via mergeSituations)
        if (dto.getSituations() != null) {
            List<PrsEmpSituation> situations = new ArrayList<>();
            for (PrsEmployeurDto.SituationDto sd : dto.getSituations()) {
                PrsEmpSituation s = new PrsEmpSituation();
                s.setId(new PrsEmpSituationId(
                    sd.getEsitOperation(),
                    sd.getEsitDtLettre(),
                    ancien.getEmpSequence()
                ));
                s.setEsitDtEffet(sd.getEsitDtEffet());
                s.setEsitRaison(sd.getEsitRaison());
                situations.add(s);
            }
            e.setSituations(situations);
        }

        // Secteurs / activités : à ajouter quand leurs Id seront connus
        // if (dto.getSecteurs() != null) { ... }
        // if (dto.getActivites() != null) { ... }

        return e;
    }

    // ==========================================
    // copierTout : utilitaire de fusion (src → dst)
    // ==========================================

    private void copierTout(PrsEmployeur src, PrsEmployeur dst) {
        // Identification
        dst.setEmpNom(src.getEmpNom());
        dst.setEmpPrenom(src.getEmpPrenom());
        dst.setEmpAbrev(src.getEmpAbrev());

        // Dates métier
        dst.setEmpDtCreeEntr(src.getEmpDtCreeEntr());
        dst.setEmpDtNaissance(src.getEmpDtNaissance());
        dst.setEmpDtDemande(src.getEmpDtDemande());
        dst.setEmpIndExempte(src.getEmpIndExempte());
        dst.setEmpDtReception(src.getEmpDtReception());
        dst.setEmpAffilPrecedent(src.getEmpAffilPrecedent());
        dst.setEmpDtEffet(src.getEmpDtEffet());
        dst.setEmpDtDecision(src.getEmpDtDecision());

        // Effectif / nature
        dst.setEmpNbreTravaill(src.getEmpNbreTravaill());
        dst.setEmpNatJuridique(src.getEmpNatJuridique());

        // Adresse physique
        dst.setEmpRue(src.getEmpRue());
        dst.setEmpLocalite(src.getEmpLocalite());
        dst.setEmpVille(src.getEmpVille());
        dst.setEmpCodePostal(src.getEmpCodePostal());
        dst.setEmpTelephone(src.getEmpTelephone());
        dst.setEmpPays(src.getEmpPays());
        dst.setEmpProvince(src.getEmpProvince());
        dst.setEmpCommune(src.getEmpCommune());
        dst.setEmpAgence(src.getEmpAgence());
        dst.setEmpColline(src.getEmpColline());
        dst.setEmpEmail(src.getEmpEmail());
        dst.setEmpFax(src.getEmpFax());

        // Contact
        dst.setEmpContacte(src.getEmpContacte());
        dst.setEmpQualiteC(src.getEmpQualiteC());
        dst.setEmpRueC(src.getEmpRueC());
        dst.setEmpLocaliteC(src.getEmpLocaliteC());
        dst.setEmpVilleC(src.getEmpVilleC());
        dst.setEmpPaysC(src.getEmpPaysC());
        dst.setEmpTelephoneC(src.getEmpTelephoneC());
        dst.setEmpCodePostalC(src.getEmpCodePostalC());

        // Postal
        dst.setEmpRueP(src.getEmpRueP());
        dst.setEmpVilleP(src.getEmpVilleP());
        dst.setEmpPaysP(src.getEmpPaysP());
        dst.setEmpFaxP(src.getEmpFaxP());
        dst.setEmpLocaliteP(src.getEmpLocaliteP());
        dst.setEmpTelephoneP(src.getEmpTelephoneP());
        dst.setEmpCodePostalP(src.getEmpCodePostalP());
        dst.setEmpEmailP(src.getEmpEmailP());

        // Affiliation / décision
        dst.setEmpFrequencePaie(src.getEmpFrequencePaie());
        dst.setEmpDtPremierEm(src.getEmpDtPremierEm());
        dst.setEmpAssurance(src.getEmpAssurance());
        dst.setEmpEtat(src.getEmpEtat());
        dst.setEmpCodeFiscal(src.getEmpCodeFiscal());
        dst.setEmpRegCommerce(src.getEmpRegCommerce());
        dst.setEmpDecision(src.getEmpDecision());
        dst.setEmpRaison(src.getEmpRaison());

        // Traçabilité (création préservée)
        dst.setEmpDtCreee(src.getEmpDtCreee());
        dst.setEmpUtilCreee(src.getEmpUtilCreee());
        dst.setEmpDtModifiee(src.getEmpDtModifiee());
        dst.setEmpUtilModifie(src.getEmpUtilModifie());

        // Complémentaires
        dst.setEmpOldAffiliation(src.getEmpOldAffiliation());
        dst.setEmpImpressionPr(src.getEmpImpressionPr());
        dst.setEmpCompte(src.getEmpCompte());
        dst.setEmpBanque(src.getEmpBanque());
        dst.setEmpMontantArie(src.getEmpMontantArie());
        dst.setEmpMontantPaye(src.getEmpMontantPaye());
        dst.setEmpMontantRest(src.getEmpMontantRest());
        dst.setEmpBanqueArieres(src.getEmpBanqueArieres());
        dst.setEmpDatePaiement(src.getEmpDatePaiement());
    }

    // ==========================================
    // mergeSituations : merge par clé métier (operation, dtLettre)
    // ==========================================

    private void mergeSituations(PrsEmployeur ancien, PrsEmployeur nouveau) {
        if (nouveau.getSituations() == null) return;

        if (ancien.getSituations() == null) ancien.setSituations(new ArrayList<>());

        // Index des situations existantes par clé métier
        Map<String, PrsEmpSituation> existing = new HashMap<>();
        for (PrsEmpSituation s : ancien.getSituations()) {
            String key = s.getId().getEsitOperation() + "|" + s.getId().getEsitDtLettre();
            existing.put(key, s);
        }

        List<PrsEmpSituation> nouvelles = new ArrayList<>();
        for (PrsEmpSituation s : nouveau.getSituations()) {
            String key = s.getEsitOperation() + "|" + s.getEsitDtLettre();
            PrsEmpSituation existante = existing.remove(key);

            PrsEmpSituation target;
            if (existante != null) {
                // Ligne existante → mise à jour
                target = existante;
                target.setEsitUtilModifie(currentUser());
                target.setEsitDtModifiee(LocalDateTime.now());
            } else {
                // Nouvelle ligne → construire la clé composite
                target = new PrsEmpSituation();
                target.setId(new PrsEmpSituationId(
                    s.getEsitOperation(),
                    s.getEsitDtLettre(),
                    ancien.getEmpSequence()
                ));
                target.setEsitUtilCree(currentUser());
                target.setEsitDtCreee(LocalDateTime.now());
            }

            target.setEsitDtEffet(s.getEsitDtEffet());
            target.setEsitRaison(s.getEsitRaison());
            target.setEsitAffiliation(ancien.getEmpAffiliation());
            target.setEmployeur(ancien);

            nouvelles.add(target);
        }

        ancien.getSituations().clear();
        ancien.getSituations().addAll(nouvelles);
        // Les entrées restantes dans `existing` = supprimées → orphanRemoval
    }

    // ==========================================
    // LOGIQUE D'HISTORIQUE (inchangée)
    // ==========================================

    private void insertHistorique(PrsEmployeur o, PrsEmployeur n) {
        Long aff = n.getEmpAffiliation();

        if (diff(o.getEmpAffiliation(), n.getEmpAffiliation())) {
            histRepo.save(build("AFFILIATION", n.getEmpSequence(),
                    str(o.getEmpAffiliation()), str(n.getEmpAffiliation()), aff));
        }
        if (diff(o.getEmpEtat(), n.getEmpEtat()))
            histRepo.save(build("ETAT", n.getEmpSequence(), o.getEmpEtat(), n.getEmpEtat(), aff));
        if (diff(o.getEmpDtEffet(), n.getEmpDtEffet()))
            histRepo.save(build("DATE AFFILIATION", n.getEmpSequence(),
                    str(o.getEmpDtEffet()), str(n.getEmpDtEffet()), aff));
        if (diff(o.getEmpAssurance(), n.getEmpAssurance()))
            histRepo.save(build("TYPE ASSURANCE", n.getEmpSequence(), o.getEmpAssurance(), n.getEmpAssurance(), aff));
        if (diff(o.getEmpDtDemande(), n.getEmpDtDemande()))
            histRepo.save(build("DATE DEMANDE", n.getEmpSequence(),
                    str(o.getEmpDtDemande()), str(n.getEmpDtDemande()), aff));
        if (diff(o.getEmpDtReception(), n.getEmpDtReception()))
            histRepo.save(build("DATE RECEPTION", n.getEmpSequence(),
                    str(o.getEmpDtReception()), str(n.getEmpDtReception()), aff));
        if (diff(o.getEmpDecision(), n.getEmpDecision()))
            histRepo.save(build("DECISION", n.getEmpSequence(), o.getEmpDecision(), n.getEmpDecision(), aff));
        if (diff(o.getEmpDtDecision(), n.getEmpDtDecision()))
            histRepo.save(build("DATE DECISION", n.getEmpSequence(),
                    str(o.getEmpDtDecision()), str(n.getEmpDtDecision()), aff));
        if (diff(o.getEmpRaison(), n.getEmpRaison()))
            histRepo.save(build("RAISON", n.getEmpSequence(), o.getEmpRaison(), n.getEmpRaison(), aff));
        if (diff(o.getEmpNom(), n.getEmpNom()))
            histRepo.save(build("NOM/RAISON SOCIALE", n.getEmpSequence(), o.getEmpNom(), n.getEmpNom(), aff));
        if (diff(o.getEmpPrenom(), n.getEmpPrenom()))
            histRepo.save(build("PRENOM", n.getEmpSequence(), o.getEmpPrenom(), n.getEmpPrenom(), aff));
        if (diff(o.getEmpDtNaissance(), n.getEmpDtNaissance()))
            histRepo.save(build("DATE NAISSANCE", n.getEmpSequence(),
                    str(o.getEmpDtNaissance()), str(n.getEmpDtNaissance()), aff));
        if (diff(o.getEmpAbrev(), n.getEmpAbrev()))
            histRepo.save(build("SIGLE", n.getEmpSequence(), o.getEmpAbrev(), n.getEmpAbrev(), aff));
        if (diff(o.getEmpRue(), n.getEmpRue()))
            histRepo.save(build("RUE PHYSIQUE", n.getEmpSequence(), o.getEmpRue(), n.getEmpRue(), aff));
        if (diff(o.getEmpLocalite(), n.getEmpLocalite()))
            histRepo.save(build("LOCALITE PHYSIQUE", n.getEmpSequence(), o.getEmpLocalite(), n.getEmpLocalite(), aff));
        if (diff(o.getEmpVille(), n.getEmpVille()))
            histRepo.save(build("VILLE PHYSIQUE", n.getEmpSequence(), o.getEmpVille(), n.getEmpVille(), aff));
        if (diff(o.getEmpPays(), n.getEmpPays()))
            histRepo.save(build("PAYS PHYSIQUE", n.getEmpSequence(), o.getEmpPays(), n.getEmpPays(), aff));
        if (diff(o.getEmpCodePostal(), n.getEmpCodePostal()))
            histRepo.save(build("CODE POSTAL PHYSIQUE", n.getEmpSequence(), o.getEmpCodePostal(), n.getEmpCodePostal(), aff));
        if (diff(o.getEmpTelephone(), n.getEmpTelephone()))
            histRepo.save(build("TELEPHONE PHYSIQUE", n.getEmpSequence(), o.getEmpTelephone(), n.getEmpTelephone(), aff));
        if (diff(o.getEmpCodeFiscal(), n.getEmpCodeFiscal()))
            histRepo.save(build("CODE FISCAL", n.getEmpSequence(), o.getEmpCodeFiscal(), n.getEmpCodeFiscal(), aff));
        if (diff(o.getEmpEmail(), n.getEmpEmail()))
            histRepo.save(build("EMAIL PHYSIQUE", n.getEmpSequence(), o.getEmpEmail(), n.getEmpEmail(), aff));
        if (diff(o.getEmpFax(), n.getEmpFax()))
            histRepo.save(build("FAX PHYSIQUE", n.getEmpSequence(), o.getEmpFax(), n.getEmpFax(), aff));
        if (diff(o.getEmpRueP(), n.getEmpRueP()))
            histRepo.save(build("RUE POSTALE", n.getEmpSequence(), o.getEmpRueP(), n.getEmpRueP(), aff));
        if (diff(o.getEmpLocaliteP(), n.getEmpLocaliteP()))
            histRepo.save(build("LOCALITE POSTALE", n.getEmpSequence(), o.getEmpLocaliteP(), n.getEmpLocaliteP(), aff));
        if (diff(o.getEmpVilleP(), n.getEmpVilleP()))
            histRepo.save(build("VILLE POSTALE", n.getEmpSequence(), o.getEmpVilleP(), n.getEmpVilleP(), aff));
        if (diff(o.getEmpPaysP(), n.getEmpPaysP()))
            histRepo.save(build("PAYS POSTALE", n.getEmpSequence(), o.getEmpPaysP(), n.getEmpPaysP(), aff));
        if (diff(o.getEmpCodePostalP(), n.getEmpCodePostalP()))
            histRepo.save(build("CODE POSTAL POSTALE", n.getEmpSequence(), o.getEmpCodePostalP(), n.getEmpCodePostalP(), aff));
        if (diff(o.getEmpTelephoneP(), n.getEmpTelephoneP()))
            histRepo.save(build("TELEPHONE POSTALE", n.getEmpSequence(), o.getEmpTelephoneP(), n.getEmpTelephoneP(), aff));
        if (diff(o.getEmpAgence(), n.getEmpAgence()))
            histRepo.save(build("AGENCE", n.getEmpSequence(), o.getEmpAgence(), n.getEmpAgence(), aff));
        if (diff(o.getEmpProvince(), n.getEmpProvince()))
            histRepo.save(build("PROVINCE", n.getEmpSequence(), o.getEmpProvince(), n.getEmpProvince(), aff));
        if (diff(o.getEmpCommune(), n.getEmpCommune()))
            histRepo.save(build("COMMUNE/ZONE", n.getEmpSequence(), o.getEmpCommune(), n.getEmpCommune(), aff));
        if (diff(o.getEmpColline(), n.getEmpColline()))
            histRepo.save(build("COLLINE/QUARTIER", n.getEmpSequence(), o.getEmpColline(), n.getEmpColline(), aff));
        if (diff(o.getEmpNatJuridique(), n.getEmpNatJuridique()))
            histRepo.save(build("NATURE JURIDIQUE", n.getEmpSequence(), o.getEmpNatJuridique(), n.getEmpNatJuridique(), aff));
        if (diff(o.getEmpRegCommerce(), n.getEmpRegCommerce()))
            histRepo.save(build("REG. COMMERCE", n.getEmpSequence(), o.getEmpRegCommerce(), n.getEmpRegCommerce(), aff));
        if (diff(o.getEmpDtCreee(), n.getEmpDtCreee()))
            histRepo.save(build("DATE CREATION ENTREPRISE", n.getEmpSequence(),
                    str(o.getEmpDtCreee()), str(n.getEmpDtCreee()), aff));
        if (diff(o.getEmpDtPremierEm(), n.getEmpDtPremierEm()))
            histRepo.save(build("DATE DE PREMIERE EMBAUCHE", n.getEmpSequence(),
                    str(o.getEmpDtPremierEm()), str(n.getEmpDtPremierEm()), aff));
        if (diff(o.getEmpNbreTravaill(), n.getEmpNbreTravaill()))
            histRepo.save(build("NOMBRE TRAVAILLEURS", n.getEmpSequence(),
                    str(o.getEmpNbreTravaill()), str(n.getEmpNbreTravaill()), aff));
        if (diff(o.getEmpContacte(), n.getEmpContacte()))
            histRepo.save(build("NOM - CONTACT", n.getEmpSequence(), o.getEmpContacte(), n.getEmpContacte(), aff));
        if (diff(o.getEmpQualiteC(), n.getEmpQualiteC()))
            histRepo.save(build("QUALITE - CONTACT", n.getEmpSequence(), o.getEmpQualiteC(), n.getEmpQualiteC(), aff));
        if (diff(o.getEmpRueC(), n.getEmpRueC()))
            histRepo.save(build("RUE - CONTACT", n.getEmpSequence(), o.getEmpRueC(), n.getEmpRueC(), aff));
        if (diff(o.getEmpLocaliteC(), n.getEmpLocaliteC()))
            histRepo.save(build("LOCALITE - CONTACT", n.getEmpSequence(), o.getEmpLocaliteC(), n.getEmpLocaliteC(), aff));
        if (diff(o.getEmpVilleC(), n.getEmpVilleC()))
            histRepo.save(build("VILLE - CONTACT", n.getEmpSequence(), o.getEmpVilleC(), n.getEmpVilleC(), aff));
        if (diff(o.getEmpPaysC(), n.getEmpPaysC()))
            histRepo.save(build("PAYS - CONTACT", n.getEmpSequence(), o.getEmpPaysC(), n.getEmpPaysC(), aff));
        if (diff(o.getEmpCodePostalC(), n.getEmpCodePostalC()))
            histRepo.save(build("CODE POSTAL - CONTACT", n.getEmpSequence(), o.getEmpCodePostalC(), n.getEmpCodePostalC(), aff));
        if (diff(o.getEmpTelephoneC(), n.getEmpTelephoneC()))
            histRepo.save(build("TELEPHONE - CONTACT", n.getEmpSequence(), o.getEmpTelephoneC(), n.getEmpTelephoneC(), aff));
        if (diff(o.getEmpFrequencePaie(), n.getEmpFrequencePaie()))
            histRepo.save(build("FREQUENCE DE PAIE", n.getEmpSequence(), o.getEmpFrequencePaie(), n.getEmpFrequencePaie(), aff));
        if (diff(o.getEmpIndExempte(), n.getEmpIndExempte()))
            histRepo.save(build("EXEMPTION INTERET", n.getEmpSequence(), o.getEmpIndExempte(), n.getEmpIndExempte(), aff));
        if (diff(o.getEmpAffilPrecedent(), n.getEmpAffilPrecedent()))
            histRepo.save(build("AFFILIATION PRECEDENTE", n.getEmpSequence(),
                    str(o.getEmpAffilPrecedent()), str(n.getEmpAffilPrecedent()), aff));
        if (diff(o.getEmpFaxP(), n.getEmpFaxP()))
            histRepo.save(build("FAX POSTALE", n.getEmpSequence(), o.getEmpFaxP(), n.getEmpFaxP(), aff));
    }

    private PrsEmpHistorique build(String libelle, Long empSeq, String avant, String apres, Long affiliation) {
        PrsEmpHistorique h = new PrsEmpHistorique();
        h.setEhisLibelle(libelle);
        h.setEhisEmpSequence(empSeq);
        h.setEhisValeurAvant(avant);
        h.setEhisValeurApres(apres);
        h.setEhisDtCreee(java.time.LocalDate.now());
        h.setEhisUtilCree(currentUser());
        h.setEhisAffiliation(affiliation);
        return h;
    }

    private String currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return "SYSTEM";
        }

        if (auth instanceof JwtAuthenticationToken jwt) {
            Jwt token = jwt.getToken();
            String email = null;
            for (String claim : List.of("email", "preferred_username", "name", "sub")) {
                String value = token.getClaimAsString(claim);
                if (value != null && !value.isBlank()) {
                    email = value;
                    break;
                }
            }
            if (email == null) return "SYSTEM";
            int atIndex = email.indexOf('@');
            if (atIndex > 0) return email.substring(0, atIndex);
            return email;
        }

        return auth.getName();
    }

    private boolean diff(Object a, Object b) {
        return !Objects.equals(a, b);
    }

    private String str(Object o) {
        return o == null ? null : o.toString();
    }

    private void copierChamps(PrsEmployeur o, PrsEmployeur n) {
        // --- Identification / affiliation ---
        o.setEmpAffiliation(n.getEmpAffiliation());
        o.setEmpNom(n.getEmpNom());
        o.setEmpPrenom(n.getEmpPrenom());
        o.setEmpAbrev(n.getEmpAbrev());

        // --- Dates métier ---
        o.setEmpDtCreee(n.getEmpDtCreee());
        o.setEmpDtNaissance(n.getEmpDtNaissance());
        o.setEmpDtDemande(n.getEmpDtDemande());
        o.setEmpIndExempte(n.getEmpIndExempte());
        o.setEmpDtReception(n.getEmpDtReception());
        o.setEmpAffilPrecedent(n.getEmpAffilPrecedent());
        o.setEmpDtEffet(n.getEmpDtEffet());
        o.setEmpDtDecision(n.getEmpDtDecision());

        // --- Effectif / nature ---
        o.setEmpNbreTravaill(n.getEmpNbreTravaill());
        o.setEmpNatJuridique(n.getEmpNatJuridique());

        // --- Adresse physique ---
        o.setEmpRue(n.getEmpRue());
        o.setEmpLocalite(n.getEmpLocalite());
        o.setEmpVille(n.getEmpVille());
        o.setEmpCodePostal(n.getEmpCodePostal());
        o.setEmpTelephone(n.getEmpTelephone());
        o.setEmpPays(n.getEmpPays());
        o.setEmpProvince(n.getEmpProvince());
        o.setEmpCommune(n.getEmpCommune());
        o.setEmpAgence(n.getEmpAgence());
        o.setEmpColline(n.getEmpColline());
        o.setEmpEmail(n.getEmpEmail());
        o.setEmpFax(n.getEmpFax());

        // --- Contact ---
        o.setEmpContacte(n.getEmpContacte());
        o.setEmpQualiteC(n.getEmpQualiteC());
        o.setEmpRueC(n.getEmpRueC());
        o.setEmpLocaliteC(n.getEmpLocaliteC());
        o.setEmpVilleC(n.getEmpVilleC());
        o.setEmpPaysC(n.getEmpPaysC());
        o.setEmpTelephoneC(n.getEmpTelephoneC());
        o.setEmpCodePostalC(n.getEmpCodePostalC());

        // --- Adresse postale ---
        o.setEmpRueP(n.getEmpRueP());
        o.setEmpVilleP(n.getEmpVilleP());
        o.setEmpPaysP(n.getEmpPaysP());
        o.setEmpFaxP(n.getEmpFaxP());
        o.setEmpLocaliteP(n.getEmpLocaliteP());
        o.setEmpTelephoneP(n.getEmpTelephoneP());
        o.setEmpCodePostalP(n.getEmpCodePostalP());
        o.setEmpEmailP(n.getEmpEmailP());

        // --- Paramètres d'affiliation ---
        o.setEmpFrequencePaie(n.getEmpFrequencePaie());
        o.setEmpDtPremierEm(n.getEmpDtPremierEm());
        o.setEmpAssurance(n.getEmpAssurance());
        o.setEmpEtat(n.getEmpEtat());
        o.setEmpCodeFiscal(n.getEmpCodeFiscal());
        o.setEmpRegCommerce(n.getEmpRegCommerce());

        // --- Décision ---
        o.setEmpDecision(n.getEmpDecision());
        o.setEmpRaison(n.getEmpRaison());

        // --- Traçabilité (création préservée) ---
        o.setEmpDtModifiee(java.time.LocalDateTime.now());
        o.setEmpUtilModifie(currentUser());

        // --- Champs complémentaires ---
        o.setEmpOldAffiliation(n.getEmpOldAffiliation());
        o.setEmpImpressionPr(n.getEmpImpressionPr());
        o.setEmpCompte(n.getEmpCompte());
        o.setEmpBanque(n.getEmpBanque());
        o.setEmpMontantArie(n.getEmpMontantArie());
        o.setEmpMontantPaye(n.getEmpMontantPaye());
        o.setEmpMontantRest(n.getEmpMontantRest());
        o.setEmpBanqueArieres(n.getEmpBanqueArieres());
        o.setEmpDatePaiement(n.getEmpDatePaiement());
    }

    // ==========================================
    // VUE LÉGÈRE (Travailleur) — inchangée
    // ==========================================

    public PrsEmployeurDto findByAffiliation(Long affiliation) {
        PrsEmployeur e = employeurRepo.findByEmpAffiliation(affiliation)
            .orElseThrow(() -> new ResourceNotFoundException(
                "Aucun employeur trouvé pour l'affiliation : " + affiliation));
        return toDto(e);
    }

    private PrsEmployeurDto toDto(PrsEmployeur e) {
        return new PrsEmployeurDto(
            e.getEmpSequence(), e.getEmpAffiliation(),
            e.getEmpNom(), e.getEmpAbrev(), e.getEmpVille(),
            e.getEmpTelephone(), e.getEmpEtat()
        );
    }

    // ==========================================
    // VUE COMPLÈTE (édition) — toFullDto
    // ==========================================

    private PrsEmployeurDto toFullDto(PrsEmployeur e) {
        PrsEmployeurDto dto = new PrsEmployeurDto(
            e.getEmpSequence(), e.getEmpAffiliation(),
            e.getEmpNom(), e.getEmpAbrev(), e.getEmpVille(),
            e.getEmpTelephone(), e.getEmpEtat()
        );

        // Étape 1
        dto.setEmpPrenom(e.getEmpPrenom());
        dto.setEmpDtCreeEntr(e.getEmpDtCreeEntr());
        dto.setEmpDtNaissance(e.getEmpDtNaissance());
        dto.setEmpDtDemande(e.getEmpDtDemande());
        dto.setEmpIndExempte(e.getEmpIndExempte());
        dto.setEmpDtReception(e.getEmpDtReception());
        dto.setEmpAffilPrecedent(e.getEmpAffilPrecedent());
        dto.setEmpDtEffet(e.getEmpDtEffet());
        dto.setEmpDtDecision(e.getEmpDtDecision());
        dto.setEmpNbreTravaill(e.getEmpNbreTravaill());
        dto.setEmpNatJuridique(e.getEmpNatJuridique());
        dto.setEmpAssurance(e.getEmpAssurance());
        dto.setEmpDtPremierEm(e.getEmpDtPremierEm());
        dto.setEmpCodeFiscal(e.getEmpCodeFiscal());
        dto.setEmpRegCommerce(e.getEmpRegCommerce());
        dto.setEmpFrequencePaie(e.getEmpFrequencePaie());
        dto.setEmpImpressionPr(e.getEmpImpressionPr());

        // Étape 2
        dto.setEmpRue(e.getEmpRue());
        dto.setEmpLocalite(e.getEmpLocalite());
        dto.setEmpCodePostal(e.getEmpCodePostal());
        dto.setEmpPays(e.getEmpPays());
        dto.setEmpProvince(e.getEmpProvince());
        dto.setEmpCommune(e.getEmpCommune());
        dto.setEmpAgence(e.getEmpAgence());
        dto.setEmpColline(e.getEmpColline());
        dto.setEmpEmail(e.getEmpEmail());
        dto.setEmpFax(e.getEmpFax());
        dto.setEmpContacte(e.getEmpContacte());
        dto.setEmpQualiteC(e.getEmpQualiteC());
        dto.setEmpRue(e.getEmpRueC());
        dto.setEmpLocalite(e.getEmpLocaliteC());
        dto.setEmpVille(e.getEmpVilleC());
        dto.setEmpPays(e.getEmpPaysC());
        dto.setEmpTelephoneC(e.getEmpTelephoneC());
        dto.setEmpCodePostal(e.getEmpCodePostalC());

        // Postal / paiement
        dto.setEmpRue(e.getEmpRueP());
        dto.setEmpVille(e.getEmpVilleP());
        dto.setEmpPays(e.getEmpPaysP());
        dto.setEmpFax(e.getEmpFaxP());
        dto.setEmpLocalite(e.getEmpLocaliteP());
        dto.setEmpTelephone(e.getEmpTelephoneP());
        dto.setEmpCodePostal(e.getEmpCodePostalP());
        dto.setEmpEmail(e.getEmpEmailP());
        dto.setEmpDecision(e.getEmpDecision());
        dto.setEmpRaison(e.getEmpRaison());

        // Complémentaires
        dto.setEmpAffiliation(e.getEmpOldAffiliation());
        dto.setEmpCompte(e.getEmpCompte());
        dto.setEmpBanque(e.getEmpBanque());
        dto.setEmpMontantArie(e.getEmpMontantArie());
        dto.setEmpMontantPaye(e.getEmpMontantPaye());
        dto.setEmpMontantRest(e.getEmpMontantRest());
        dto.setEmpBanqueArieres(e.getEmpBanqueArieres());
        dto.setEmpDatePaiement(e.getEmpDatePaiement());

        // Audit
        dto.setEmpDtCreee(e.getEmpDtCreee());
        dto.setEmpUtilCreee(e.getEmpUtilCreee());
        dto.setEmpDtModifiee(e.getEmpDtModifiee());
        dto.setEmpUtilModifie(e.getEmpUtilModifie());

        // Situations (sans esitSequence)
        if (e.getSituations() != null) {
            List<PrsEmployeurDto.SituationDto> situations = new ArrayList<>();
            for (PrsEmpSituation s : e.getSituations()) {
                PrsEmployeurDto.SituationDto sd = new PrsEmployeurDto.SituationDto();
                sd.setEsitOperation(s.getEsitOperation());
                sd.setEsitDtLettre(s.getEsitDtLettre());
                sd.setEsitDtEffet(s.getEsitDtEffet());
                sd.setEsitRaison(s.getEsitRaison());
                situations.add(sd);
            }
            dto.setSituations(situations);
        }

        // Secteurs / activités : à compléter quand leurs Id seront connus

        return dto;
    }
}