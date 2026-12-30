package com.example.showspot.models;

import jakarta.persistence.Entity;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity(name = "users")
public class User extends BaseModel{
    private String name;
    @jakarta.persistence.Column(unique = true, nullable = false)
    private String email;
    private String phoneNumber;
    private String password;
}
