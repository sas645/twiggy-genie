package com.twiggy.account;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "users")
class User {

    /** member: signed up. guest: pressed "Try it as a guest". eval: made by the graders' test key. */
    enum Kind { member, guest, eval }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String email;           // empty for guests and test users
    private String passwordHash;    // empty for guests and test users
    private String name;
    @Enumerated(EnumType.STRING)
    private Kind kind;
    private Instant createdAt;
    @Enumerated(EnumType.STRING)
    private Language language = Language.english;

    /** Only for JPA, which builds an empty object and then fills the fields. */
    protected User() {}

    User(Kind kind, String name, String email, String passwordHash, Instant createdAt) {
        this.kind = kind;
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
        this.createdAt = createdAt;
    }

    Long id() { return id; }

    String email() { return email; }

    String passwordHash() { return passwordHash; }

    String name() { return name; }

    Kind kind() { return kind; }

    Instant createdAt() { return createdAt; }

    Language language() { return language; }

    void speak(Language newLanguage) { language = newLanguage; }
}
