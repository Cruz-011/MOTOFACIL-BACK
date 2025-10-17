package com.motofacil.entity;

import jakarta.persistence.*;

@Entity
public class Moto {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String motoId;
    private String patioId;
    private double x;
    private double y;

    // Getters e Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getMotoId() { return motoId; }
    public void setMotoId(String motoId) { this.motoId = motoId; }
    public String getPatioId() { return patioId; }
    public void setPatioId(String patioId) { this.patioId = patioId; }
    public double getX() { return x; }
    public void setX(double x) { this.x = x; }
    public double getY() { return y; }
    public void setY(double y) { this.y = y; }
}
