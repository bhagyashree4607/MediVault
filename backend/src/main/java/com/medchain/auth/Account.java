package com.medchain.auth;

import jakarta.persistence.*;

@Entity
@Table(name="app_users")
public class Account {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    @Column(nullable=false,length=100) String name;
    @Column(nullable=false,unique=true,length=190) String email;
    @Column(name="password_hash",nullable=false,length=100) String passwordHash;
    @Column(nullable=false,length=20) String role;
    @Column(nullable=false) boolean active=true;
    protected Account() {}
    Account(String name,String email,String hash,String role) {
        this.name=name; this.email=email; this.passwordHash=hash; this.role=role;
    }
}
