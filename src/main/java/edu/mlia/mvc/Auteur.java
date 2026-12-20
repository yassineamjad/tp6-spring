package edu.mlia.mvc;
import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
class Auteur {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    @Column(nullable = false) String nom;
    @Column(nullable = false) String nationalite;
    @OneToMany(mappedBy = "auteur") List<Livre> livres = new ArrayList<>();
    protected Auteur() {}
    public Long getId() { return id; }
    public String getNom() { return nom; }
    public String getNationalite() { return nationalite; }
}
