package com.example.showspot.models;

import com.example.showspot.models.enums.Features;
import com.example.showspot.models.enums.Languages;
import jakarta.persistence.Entity;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@Entity
public class Movie extends BaseModel{
    private String name;
    @jakarta.persistence.ElementCollection
    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    private List<Features> featuresList;
    @jakarta.persistence.ElementCollection
    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    private List<Languages> languages;
    private int duration;
    private int rating;

}
