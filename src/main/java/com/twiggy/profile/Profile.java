package com.twiggy.profile;

import com.twiggy.common.Allergen;
import com.twiggy.common.City;
import com.twiggy.common.Refusal;
import com.twiggy.common.RefusalCode;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.util.SortedSet;
import java.util.TreeSet;
import org.hibernate.annotations.SortNatural;

/** What one user may eat, where they are and what they like to spend. Every safety check reads it. */
@Entity
@Table(name = "profiles")
public class Profile {

    private static final int DEFAULT_BUDGET = 500;
    private static final int LONGEST_ADDRESS = 300;

    @Id
    private Long userId;
    @Enumerated(EnumType.STRING)
    private Diet diet;
    @Enumerated(EnumType.STRING)
    private City city;
    private int budget;
    private String address;
    private double lat;
    private double lng;

    @ElementCollection(fetch = FetchType.EAGER)     // always loaded with the profile: a check must never miss them
    @CollectionTable(name = "profile_allergens", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "allergen")
    @Enumerated(EnumType.STRING)
    @SortNatural
    private SortedSet<Allergen> allergens = new TreeSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "profile_unverified_allergens", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "word")
    @SortNatural
    private SortedSet<String> unverifiedAllergens = new TreeSet<>();

    /** Only for JPA, which builds an empty object and then fills the fields. */
    protected Profile() {}

    public Profile(Long userId, ProfileInput input) {
        this.userId = userId;
        change(input);
    }

    /** Checks and stores what the person typed. This is the only way into the fields. */
    public void change(ProfileInput input) {
        if (input.budget() != null && input.budget() < 1) {
            throw new Refusal(RefusalCode.INVALID_BUDGET, "A budget of " + input.budget() + " can't buy anything.");
        }
        if (input.address() != null && input.address().length() > LONGEST_ADDRESS) {
            throw new Refusal(RefusalCode.INVALID_ADDRESS, "The address is too long.");
        }
        diet = Diet.read(input.diet());
        city = City.read(input.city());
        budget = input.budget() == null ? DEFAULT_BUDGET : input.budget();
        address = input.address() == null || input.address().isBlank() ? "City centre, " + city : input.address().strip();
        lat = city.lat();
        lng = city.lng();

        AllergenNormalizer.Result words = AllergenNormalizer.normalize(input.allergens());
        allergens.clear();
        allergens.addAll(words.known());
        unverifiedAllergens.clear();
        unverifiedAllergens.addAll(words.unverified());
    }

    public Long userId() { return userId; }

    public Diet diet() { return diet; }

    public City city() { return city; }

    public int budget() { return budget; }

    public String address() { return address; }

    public double lat() { return lat; }

    public double lng() { return lng; }

    public SortedSet<Allergen> allergens() { return allergens; }

    public SortedSet<String> unverifiedAllergens() { return unverifiedAllergens; }
}
