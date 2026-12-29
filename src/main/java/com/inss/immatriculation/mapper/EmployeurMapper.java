package com.inss.immatriculation.mapper;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import com.inss.immatriculation.dto.PrsEmployeurDto;
import com.inss.immatriculation.pojo.PrsEmpActivite;
import com.inss.immatriculation.pojo.PrsEmpSecteur;
import com.inss.immatriculation.pojo.PrsEmpSituation;
import com.inss.immatriculation.pojo.PrsEmployeur;

@Component
public class EmployeurMapper {

    // --- Vue légère : appelée par /by-affiliation (Travailleur) ---
    // Utilise le constructeur 7 args → JSON minimal, aucune régression
    public PrsEmployeurDto toPrsDto(PrsEmployeur e) {
        if (e == null) return null;
        return new PrsEmployeurDto(
            e.getEmpSequence(),
            e.getEmpAffiliation(),
            e.getEmpNom(),
            e.getEmpAbrev(),
            e.getEmpVille(),
            e.getEmpTelephone(),
            e.getEmpEtat()
        );
    }

    // --- Vue complète : appelée par /affiliation (édition) ---
    public PrsEmployeurDto toFullDto(PrsEmployeur e) {
        if (e == null) return null;

        // On part du constructeur 7 args pour les champs de base
        PrsEmployeurDto dto = new PrsEmployeurDto(
            e.getEmpSequence(),
            e.getEmpAffiliation(),
            e.getEmpNom(),
            e.getEmpAbrev(),
            e.getEmpVille(),
            e.getEmpTelephone(),
            e.getEmpEtat()
        );

        // Puis on complète les nouveaux champs
        dto.setEmpPrenom(e.getEmpPrenom());
        dto.setEmpDtDemande(e.getEmpDtDemande());
        dto.setEmpDtReception(e.getEmpDtReception());
        dto.setEmpAssurance(e.getEmpAssurance());
        dto.setEmpIndExempte(e.getEmpIndExempte());
        dto.setEmpNatJuridique(e.getEmpNatJuridique());
        dto.setEmpAgence(e.getEmpAgence());
        dto.setEmpProvince(e.getEmpProvince());
        dto.setEmpCommune(e.getEmpCommune());
        dto.setEmpColline(e.getEmpColline());
        dto.setEmpDtPremierEm(e.getEmpDtPremierEm());
        dto.setEmpDtCreeEntr(e.getEmpDtCreeEntr());
        dto.setEmpDtNaissance(e.getEmpDtNaissance());
        dto.setEmpNbreTravaill(e.getEmpNbreTravaill());
        dto.setEmpCodeFiscal(e.getEmpCodeFiscal());
        dto.setEmpRegCommerce(e.getEmpRegCommerce());
        dto.setEmpFrequencePaie(e.getEmpFrequencePaie());
        dto.setEmpImpressionPr(e.getEmpImpressionPr());
        dto.setEmpAffilPrecedent(e.getEmpAffilPrecedent());
        dto.setEmpCompte(e.getEmpCompte());

        dto.setEmpRue(e.getEmpRue());
        dto.setEmpLocalite(e.getEmpLocalite());
        dto.setEmpEmail(e.getEmpEmail());
        dto.setEmpContacte(e.getEmpContacte());
        dto.setEmpQualiteC(e.getEmpQualiteC());
        dto.setEmpTelephoneC(e.getEmpTelephoneC());

        if (e.getSecteurs() != null) {
            List<PrsEmployeurDto.SecteurDto> secteurs = new ArrayList<>();
            for (PrsEmpSecteur s : e.getSecteurs()) {
                PrsEmployeurDto.SecteurDto sd = new PrsEmployeurDto.SecteurDto();
                //sd.setEsecSequence(s.getEsecEmpSequence());
                sd.setEsecSecteur(s.getEsecSecteur());
                secteurs.add(sd);
            }
            dto.setSecteurs(secteurs);
        }

        if (e.getActivites() != null) {
            List<PrsEmployeurDto.ActiviteDto> activites = new ArrayList<>();
            for (PrsEmpActivite a : e.getActivites()) {
                PrsEmployeurDto.ActiviteDto ad = new PrsEmployeurDto.ActiviteDto();
               // ad.setEactSequence(a.getEactEmpSequence());
                ad.setEactActivite(a.getEactActivite());
                ad.setEactDtDebut(a.getEactDtDebut());
                ad.setEactDtFin(a.getEactDtFin());
                activites.add(ad);
            }
            dto.setActivites(activites);
        }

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

        return dto;
    }
}