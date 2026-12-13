package com.inss.immatriculation.repository;

import com.inss.immatriculation.pojo.PrsTravailleur;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PrsTravailleurRepository extends JpaRepository<PrsTravailleur, String> {
    
    // Pour vérifier si un travailleur existe déjà par son CNI
    Optional<PrsTravailleur> findByTrvCni(String trvCni);
    
    // Pour vérifier si un travailleur existe déjà par son nom et prénom
    Optional<PrsTravailleur> findByTrvNomAndTrvPrenom(String trvNom, String trvPrenom);
    
    // Pour rechercher par immatriculation
    Optional<PrsTravailleur> findByTrvImmatriculation(String trvImmatriculation);
    
    // Charge les relations ET les services dès la requête
    @Query("SELECT DISTINCT t FROM PrsTravailleur t " +
           "LEFT JOIN FETCH t.relations " +
           "LEFT JOIN FETCH t.services " +
           "WHERE t.trvImmatriculation = :immat")
    Optional<PrsTravailleur> findWithRelationsByImmat(@Param("immat") String immat);

    // Ou pour la liste complète
    @Query("SELECT DISTINCT t FROM PrsTravailleur t " +
           "LEFT JOIN FETCH t.relations " +
           "LEFT JOIN FETCH t.services")
    List<PrsTravailleur> findAllWithRelations();
}