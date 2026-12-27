package com.inss.immatriculation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import com.inss.immatriculation.mapper.TravailleurMapper;
import com.inss.immatriculation.pojo.PrsRelation;
import com.inss.immatriculation.pojo.PrsTravailleur;
import com.inss.immatriculation.pojo.PrsTrvService;
import com.inss.immatriculation.repository.PrsRelationRepository;
import com.inss.immatriculation.repository.PrsTravailleurRepository;
import com.inss.immatriculation.repository.PrsTrvServiceRepository;

@ExtendWith(MockitoExtension.class)
class PrsTravailleurServiceTest {

    @Mock PrsTravailleurRepository travailleurRepo;
    @Mock PrsRelationRepository relationRepo;
    @Mock PrsTrvServiceRepository serviceRepo;
    @Mock JdbcTemplate jdbcTemplate;
    @Mock TravailleurMapper mapper;

    @InjectMocks PrsTravailleurService service;

    // ---------- save ----------

    @Test
    void save_sansService_leveException() {
        PrsTravailleur t = new PrsTravailleur();
        t.setServices(List.of());

        assertThatThrownBy(() -> service.save(t))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("rattaché à un service");
    }

    @Test
    void save_serviceSansAffiliation_leveException() {
        PrsTravailleur t = new PrsTravailleur();
        PrsTrvService s = new PrsTrvService();
        s.setTserAffiliation(null);
        t.setServices(List.of(s));

        assertThatThrownBy(() -> service.save(t))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("affiliation");
    }

    @Test
    void save_sansImmatriculation_genereUnNumero() {
        PrsTravailleur t = new PrsTravailleur();
        PrsTrvService s = new PrsTrvService();
        s.setTserAffiliation(1L);
        t.setServices(List.of(s));

        when(jdbcTemplate.queryForObject(anyString(), eq(String.class))).thenReturn("000123");
        when(travailleurRepo.existsById("000123")).thenReturn(false);
        when(travailleurRepo.save(any(PrsTravailleur.class)))
            .thenAnswer(i -> i.getArgument(0));

        PrsTravailleur result = service.save(t);

        assertThat(result.getTrvImmatriculation()).isEqualTo("000123");
        assertThat(result.getTrvDtCreee()).isNotNull();
        verify(jdbcTemplate).queryForObject(anyString(), eq(String.class));
    }

    @Test
    void save_immatriculationDejaExistante_leveException() {
        PrsTravailleur t = new PrsTravailleur();
        PrsTrvService s = new PrsTrvService();
        s.setTserAffiliation(1L);
        t.setServices(List.of(s));

        when(jdbcTemplate.queryForObject(anyString(), eq(String.class))).thenReturn("000123");
        when(travailleurRepo.existsById("000123")).thenReturn(true);

        assertThatThrownBy(() -> service.save(t))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("déjà existant");
    }

    // ---------- delete ----------

    @Test
    void delete_avecRelations_leveException() {
        PrsTravailleur t = new PrsTravailleur();
        t.setRelations(List.of(new PrsRelation()));
        t.setServices(List.of());
        when(travailleurRepo.findById("000123")).thenReturn(Optional.of(t));

        assertThatThrownBy(() -> service.delete("000123"))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("relations");
    }

    @Test
    void delete_avecServices_leveException() {
        PrsTravailleur t = new PrsTravailleur();
        t.setRelations(List.of());
        t.setServices(List.of(new PrsTrvService()));
        when(travailleurRepo.findById("000123")).thenReturn(Optional.of(t));

        assertThatThrownBy(() -> service.delete("000123"))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("services");
    }

    @Test
    void delete_sansRelationsNiServices_supprime() {
        PrsTravailleur t = new PrsTravailleur();
        t.setRelations(List.of());
        t.setServices(List.of());
        when(travailleurRepo.findById("000123")).thenReturn(Optional.of(t));

        service.delete("000123");

        verify(travailleurRepo).deleteById("000123");
    }

    @Test
    void delete_travailleurIntrouvable_leveException() {
        when(travailleurRepo.findById("000123")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete("000123"))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("introuvable");
    }

    // ---------- update ----------

    @Test
    void update_travailleurIntrouvable_leveException() {
        when(travailleurRepo.findById("000123")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update("000123", new PrsTravailleur()))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("introuvable");
    }

    @Test
    void update_champsSimples_misAJour() {
        PrsTravailleur existant = new PrsTravailleur();
        existant.setTrvImmatriculation("000123");
        existant.setRelations(List.of());
        existant.setServices(List.of());

        PrsTravailleur modifie = new PrsTravailleur();
        modifie.setTrvNom("Doe");
        modifie.setTrvPrenom("John");
        modifie.setTrvEmail("john@example.com");
        modifie.setRelations(List.of());
        modifie.setServices(List.of());

        when(travailleurRepo.findById("000123")).thenReturn(Optional.of(existant));
        when(travailleurRepo.save(any(PrsTravailleur.class)))
            .thenAnswer(i -> i.getArgument(0));

        PrsTravailleur result = service.update("000123", modifie);

        assertThat(result.getTrvNom()).isEqualTo("Doe");
        assertThat(result.getTrvPrenom()).isEqualTo("John");
        assertThat(result.getTrvEmail()).isEqualTo("john@example.com");
        assertThat(result.getTrvDtModifiee()).isNotNull();
    }
}