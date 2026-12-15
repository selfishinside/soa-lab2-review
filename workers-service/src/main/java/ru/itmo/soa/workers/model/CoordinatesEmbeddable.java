package ru.itmo.soa.workers.model;

import jakarta.persistence.Embeddable;
import jakarta.persistence.Column;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;

@Embeddable
public class CoordinatesEmbeddable {

    @NotNull
    @Max(225)
    @Column(nullable = false)
    private Integer x;

    @NotNull
    @Column(nullable = false)
    private Double y;

    public CoordinatesEmbeddable() {
    }

    public CoordinatesEmbeddable(Integer x, Double y) {
        this.x = x;
        this.y = y;
    }

    public Integer getX() {
        return x;
    }

    public void setX(Integer x) {
        this.x = x;
    }

    public Double getY() {
        return y;
    }

    public void setY(Double y) {
        this.y = y;
    }
}