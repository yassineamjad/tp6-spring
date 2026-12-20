package edu.mlia.mvc;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
class Emprunt {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    @Column(nullable = false) LocalDate dateEmprunt;
    @Column(nullable = false) LocalDate dateRetourPrevue;
    LocalDate dateRetourReelle;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) Livre livre;
    protected Emprunt() {}

    String statut(LocalDate today) {
        if (dateRetourReelle != null) return "RETOURNE";
        return dateRetourPrevue.isBefore(today) ? "EN_RETARD" : "EN_COURS";
    }
}
