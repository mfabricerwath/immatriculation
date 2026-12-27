package com.inss.immatriculation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.rest.webmvc.ResourceNotFoundException;
import org.springframework.jdbc.core.JdbcTemplate;

import com.inss.immatriculation.dto.PrsEmployeurDto;
import com.inss.immatriculation.pojo.PrsEmpActivite;
import com.inss.immatriculation.pojo.PrsEmpHistorique;
import com.inss.immatriculation.pojo.PrsEmployeur;
import com.inss.immatriculation.repository.PrsDocumentRepository;
import com.inss.immatriculation.repository.PrsEmpActiviteRepository;
import com.inss.immatriculation.repository.PrsEmpHistoriqueRepository;
import com.inss.immatriculation.repository.PrsEmpSecteurRepository;
import com.inss.immatriculation.repository.PrsEmpSituationRepository;
import com.inss.immatriculation.repository.PrsEmpSousSecteurRepository;
import com.inss.immatriculation.repository.PrsEmployeurRepository;

@ExtendWith(MockitoExtension.class)
class PrsEmployeurServiceTest {

    @Mock PrsEmployeurRepository employeurRepo;
    @Mock PrsEmpHistoriqueRepository histRepo;
    @Mock PrsEmpActiviteRepository activiteRepo;
    @Mock PrsEmpSituationRepository situationRepo;
    @Mock PrsEmpSecteurRepository secteurRepo;
    @Mock PrsEmpSousSecteurRepository sousSecteurRepo;
    @Mock PrsDocumentRepository documentRepo;
    @Mock JdbcTemplate jdbcTemplate;

    @InjectMocks PrsEmployeurService service;

    // ==========================================
    // save()
    // ==========================================

    @Test
    void save_doublonNomEtDateNaissance_leveException() {
        PrsEmployeur e = new PrsEmployeur();
        e.setEmpNom("ACME");
        e.setEmpDtNaissance(LocalDate.of(2000, 1, 1));
        when(employeurRepo.countByEmpNomAndEmpDtNaissance(anyString(), any())).thenReturn(1L);

        assertThatThrownBy(() -> service.save(e))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("PRS-000007");
    }

    @Test
    void save_assuranceN_sansTravailleurs_leveException() {
        PrsEmployeur e = new PrsEmployeur();
        e.setEmpAssurance("N");
        e.setEmpNbreTravaill(0L);

        assertThatThrownBy(() -> service.save(e))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("PRS-000008");
    }

    @Test
    void save_sansAffiliation_genereAffiliation() {
        PrsEmployeur e = new PrsEmployeur();
        e.setEmpAffiliation(null);
        e.setEmpSequence(null);

        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class))).thenReturn(42L);
        when(employeurRepo.saveAndFlush(any(PrsEmployeur.class))).thenAnswer(i -> i.getArgument(0));
        when(employeurRepo.save(any(PrsEmployeur.class))).thenAnswer(i -> i.getArgument(0));

        PrsEmployeur result = service.save(e);

        assertThat(result.getEmpAffiliation()).isEqualTo(42L);
        assertThat(result.getEmpDtCreee()).isNotNull();
    }

    @Test
    void save_avecActivites_rattacheEtMetAJourAudit() {
        PrsEmployeur e = new PrsEmployeur();
        e.setEmpAffiliation(42L);
        e.setEmpSequence(1L);
        PrsEmpActivite a = new PrsEmpActivite();
        e.setActivites(List.of(a));
        e.setSecteurs(List.of());
        e.setSituations(List.of());

        when(employeurRepo.saveAndFlush(any(PrsEmployeur.class))).thenAnswer(i -> i.getArgument(0));
        when(employeurRepo.save(any(PrsEmployeur.class))).thenAnswer(i -> i.getArgument(0));

        PrsEmployeur result = service.save(e);

        assertThat(result.getActivites()).hasSize(1);
        assertThat(a.getEactAffiliation()).isEqualTo(42L);
        assertThat(a.getEactDtCreee()).isNotNull();
    }

    @Test
    void save_avecAffiliationExistante_neGenerePas() {
        PrsEmployeur e = new PrsEmployeur();
        e.setEmpAffiliation(99L);
        e.setEmpSequence(1L);
        e.setActivites(List.of());
        e.setSecteurs(List.of());
        e.setSituations(List.of());

        when(employeurRepo.saveAndFlush(any(PrsEmployeur.class))).thenAnswer(i -> i.getArgument(0));
        when(employeurRepo.save(any(PrsEmployeur.class))).thenAnswer(i -> i.getArgument(0));

        PrsEmployeur result = service.save(e);

        assertThat(result.getEmpAffiliation()).isEqualTo(99L);
        verify(jdbcTemplate, never()).queryForObject(anyString(), eq(Long.class));
    }

    // ==========================================
    // delete()
    // ==========================================

    @Test
    void delete_employeurIntrouvable_leveException() {
        when(employeurRepo.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(1L))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("introuvable");
    }

    @Test
    void delete_avecActivites_leveException() {
        PrsEmployeur e = new PrsEmployeur();
        when(employeurRepo.findById(1L)).thenReturn(Optional.of(e));
        when(activiteRepo.existsById_EactEmpSequence(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.delete(1L))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("activités");
    }

    @Test
    void delete_avecSituations_leveException() {
        PrsEmployeur e = new PrsEmployeur();
        when(employeurRepo.findById(1L)).thenReturn(Optional.of(e));
        when(activiteRepo.existsById_EactEmpSequence(1L)).thenReturn(false);
        when(situationRepo.existsById_EsitEmpSequence(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.delete(1L))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("situations");
    }

    @Test
    void delete_avecSecteurs_leveException() {
        PrsEmployeur e = new PrsEmployeur();
        when(employeurRepo.findById(1L)).thenReturn(Optional.of(e));
        when(activiteRepo.existsById_EactEmpSequence(1L)).thenReturn(false);
        when(situationRepo.existsById_EsitEmpSequence(1L)).thenReturn(false);
        when(secteurRepo.existsById_EsecEmpSequence(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.delete(1L))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("secteurs");
    }

    @Test
    void delete_avecDocuments_leveException() {
        PrsEmployeur e = new PrsEmployeur();
        e.setEmpAffiliation(42L);
        when(employeurRepo.findById(1L)).thenReturn(Optional.of(e));
        when(activiteRepo.existsById_EactEmpSequence(1L)).thenReturn(false);
        when(situationRepo.existsById_EsitEmpSequence(1L)).thenReturn(false);
        when(secteurRepo.existsById_EsecEmpSequence(1L)).thenReturn(false);
        when(documentRepo.existsByDocAffiliation(42L)).thenReturn(true);

        assertThatThrownBy(() -> service.delete(1L))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("documents");
    }

    @Test
    void delete_sansEnfants_supprime() {
        PrsEmployeur e = new PrsEmployeur();
        e.setEmpAffiliation(42L);
        when(employeurRepo.findById(1L)).thenReturn(Optional.of(e));
        when(activiteRepo.existsById_EactEmpSequence(1L)).thenReturn(false);
        when(situationRepo.existsById_EsitEmpSequence(1L)).thenReturn(false);
        when(secteurRepo.existsById_EsecEmpSequence(1L)).thenReturn(false);
        when(documentRepo.existsByDocAffiliation(42L)).thenReturn(false);

        service.delete(1L);

        verify(employeurRepo).deleteById(1L);
    }

    // ==========================================
    // update()
    // ==========================================

    @Test
    void update_employeurIntrouvable_leveException() {
        when(employeurRepo.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(1L, new PrsEmployeur()))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("introuvable");
    }

    @Test
    void update_doublonNomDate_leveException() {
        PrsEmployeur ancien = new PrsEmployeur();
        PrsEmployeur nouveau = new PrsEmployeur();
        nouveau.setEmpNom("ACME");
        nouveau.setEmpDtNaissance(LocalDate.of(2000, 1, 1));
        when(employeurRepo.findById(1L)).thenReturn(Optional.of(ancien));
        when(employeurRepo.countByEmpNomAndEmpDtNaissance(anyString(), any())).thenReturn(2L);

        assertThatThrownBy(() -> service.update(1L, nouveau))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("PRS-000007");
    }

    @Test
    void update_assuranceN_sansTravailleurs_leveException() {
        PrsEmployeur ancien = new PrsEmployeur();
        PrsEmployeur nouveau = new PrsEmployeur();
        nouveau.setEmpAssurance("N");
        nouveau.setEmpNbreTravaill(0L);
        when(employeurRepo.findById(1L)).thenReturn(Optional.of(ancien));

        assertThatThrownBy(() -> service.update(1L, nouveau))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("PRS-000008");
    }

    @Test
    void update_sansAncienneDecisionA_neCreePasHistorique() {
        PrsEmployeur ancien = new PrsEmployeur();
        ancien.setEmpDecision("N");
        ancien.setEmpNom("Old");
        PrsEmployeur nouveau = new PrsEmployeur();
        nouveau.setEmpNom("New");
        when(employeurRepo.findById(1L)).thenReturn(Optional.of(ancien));
        when(employeurRepo.save(any(PrsEmployeur.class))).thenAnswer(i -> i.getArgument(0));

        PrsEmployeur result = service.update(1L, nouveau);

        assertThat(result.getEmpNom()).isEqualTo("New");
        verify(histRepo, never()).save(any(PrsEmpHistorique.class));
    }

    @Test
    void update_ancienneDecisionA_creeHistoriquePourChampsModifies() {
        PrsEmployeur ancien = new PrsEmployeur();
        ancien.setEmpDecision("A");
        ancien.setEmpSequence(1L);
        ancien.setEmpAffiliation(42L);
        ancien.setEmpNom("Old");
        ancien.setEmpEtat("ACTIF");

        PrsEmployeur nouveau = new PrsEmployeur();
        nouveau.setEmpDecision("A");
        nouveau.setEmpSequence(1L);
        nouveau.setEmpAffiliation(42L);
        nouveau.setEmpNom("New");
        nouveau.setEmpEtat("INACTIF");

        when(employeurRepo.findById(1L)).thenReturn(Optional.of(ancien));
        when(employeurRepo.save(any(PrsEmployeur.class))).thenAnswer(i -> i.getArgument(0));

        service.update(1L, nouveau);

        // On s'attend à au moins 2 entrées d'historique : NOM et ETAT
        verify(histRepo, org.mockito.Mockito.atLeast(2)).save(any(PrsEmpHistorique.class));
    }

    // ==========================================
    // findByAffiliation()
    // ==========================================

    @Test
    void findByAffiliation_existe_retourneDto() {
        PrsEmployeur e = new PrsEmployeur();
        e.setEmpSequence(1L);
        e.setEmpAffiliation(42L);
        e.setEmpNom("ACME");
        e.setEmpVille("Paris");
        when(employeurRepo.findByEmpAffiliation(42L)).thenReturn(Optional.of(e));

        PrsEmployeurDto dto = service.findByAffiliation(42L);

        assertThat(dto).isNotNull();
        assertThat(dto.getEmpAffiliation()).isEqualTo(42L);
        assertThat(dto.getEmpNom()).isEqualTo("ACME");
    }

    @Test
    void findByAffiliation_inexistant_leveResourceNotFound() {
        when(employeurRepo.findByEmpAffiliation(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findByAffiliation(42L))
            .isInstanceOf(ResourceNotFoundException.class)
            .hasMessageContaining("42");
    }
}