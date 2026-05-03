package com.fingerprint.test.entity;


import jakarta.persistence.*;
import lombok.Data;
import lombok.Generated;
import lombok.Getter;

@Entity
@Data
public class Student {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private String address;

    @Column(columnDefinition = "TEXT")
    private String fingerprintTemplate;



}
