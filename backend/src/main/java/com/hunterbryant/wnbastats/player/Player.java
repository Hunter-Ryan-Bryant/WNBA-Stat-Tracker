package com.hunterbryant.wnbastats.player;

import com.hunterbryant.wnbastats.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.Objects;

/**
 * A person, identified globally by {@code slug} (e.g. {@code aja-wilson}) across every league
 * they appear in. League-specific facts such as position live on the stint, not here.
 */
@Entity
@Table(name = "player")
public class Player extends BaseEntity {

    @Column(nullable = false, unique = true, updatable = false)
    private String slug;

    @Column(name = "first_name")
    private String firstName;

    @Column(name = "last_name")
    private String lastName;

    @Column(name = "display_name", nullable = false)
    private String displayName;

    @Column(name = "height_in")
    private Integer heightInches;

    @Column(name = "birth_date")
    private LocalDate birthDate;

    private String college;

    private String country;

    protected Player() {
    }

    public Player(String slug, String displayName) {
        this.slug = Objects.requireNonNull(slug, "slug");
        this.displayName = Objects.requireNonNull(displayName, "displayName");
    }

    /** Replaces bio details; callers merging data from several sources decide precedence. */
    public void updateBio(String firstName, String lastName, String displayName, Integer heightInches,
                          LocalDate birthDate, String college, String country) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.displayName = Objects.requireNonNull(displayName, "displayName");
        this.heightInches = heightInches;
        this.birthDate = birthDate;
        this.college = college;
        this.country = country;
    }

    public String getSlug() {
        return slug;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Integer getHeightInches() {
        return heightInches;
    }

    public LocalDate getBirthDate() {
        return birthDate;
    }

    public String getCollege() {
        return college;
    }

    public String getCountry() {
        return country;
    }

    // Natural-key equality: slugs are immutable and globally unique.
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Player other && Objects.equals(getSlug(), other.getSlug());
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(getSlug());
    }

    @Override
    public String toString() {
        return "Player[" + slug + "]";
    }
}
