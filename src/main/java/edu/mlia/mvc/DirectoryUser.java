package edu.mlia.mvc;

import jakarta.persistence.*;

@Entity
@Table(name = "directory_users")
class DirectoryUser {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    @Column(nullable = false)
    String name;
    @Column(nullable = false, unique = true)
    String username;
    @Column(nullable = false, unique = true)
    String email;

    protected DirectoryUser() {}
}
