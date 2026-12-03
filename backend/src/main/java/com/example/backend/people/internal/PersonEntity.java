package com.example.backend.people.internal;

import com.example.contracts.people.Person;
import com.example.contracts.people.PersonInput;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "person")
public class PersonEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "surname", nullable = false)
    private String surname;

    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;

    @Column(name = "date_of_death")
    private LocalDate dateOfDeath;

    protected PersonEntity() {
        // JPA
    }

    public static PersonEntity from(PersonInput input) {
        PersonEntity entity = new PersonEntity();
        entity.replaceWith(input);
        return entity;
    }

    /** Full replacement of the editable values; the id never changes. */
    public void replaceWith(PersonInput input) {
        this.name = input.getName();
        this.surname = input.getSurname();
        this.dateOfBirth = input.getDateOfBirth();
        this.dateOfDeath = input.getDateOfDeath();
    }

    public Person toPerson() {
        return new Person(id, name, surname, dateOfBirth, dateOfDeath);
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getSurname() {
        return surname;
    }
}
