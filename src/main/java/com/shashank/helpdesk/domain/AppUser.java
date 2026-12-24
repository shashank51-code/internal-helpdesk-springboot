package com.shashank.helpdesk.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "app_users")
public class AppUser {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false,unique=true,length=80) private String username;
    @Column(nullable=false,length=120) private String displayName;
    @Column(nullable=false,length=100) private String passwordHash;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=24) private Role role;
    protected AppUser() {}
    public AppUser(String username,String displayName,String passwordHash,Role role) {
        this.username=username; this.displayName=displayName; this.passwordHash=passwordHash; this.role=role;
    }
    public Long getId(){return id;} public String getUsername(){return username;}
    public String getDisplayName(){return displayName;} public String getPasswordHash(){return passwordHash;}
    public Role getRole(){return role;}
}
