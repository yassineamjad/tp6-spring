package edu.mlia.mvc;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
class Livre {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    @Column(nullable = false) String titre;
    @Column(nullable = false, unique = true) String isbn;
    @Column(nullable = false) String categorie;
    @Column(nullable = false) LocalDate dateParution;
    @Column(nullable = false) boolean disponible = true;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) Auteur auteur;
    protected Livre() {}
    public Long getId() { return id; }
    public String getTitre() { return titre; }
}
