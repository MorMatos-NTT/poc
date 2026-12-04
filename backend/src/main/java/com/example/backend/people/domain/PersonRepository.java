package com.example.backend.people.domain;

import com.example.contracts.people.Person;
import com.example.contracts.people.PersonInput;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

/** JDBC persistence of people. Plain SQL that runs on H2 (PostgreSQL mode) and PostgreSQL (ADR-0001). */
@Repository
class PersonRepository {

    private static final String SELECT = "SELECT id, name, surname, date_of_birth, date_of_death FROM person";

    private final JdbcClient jdbc;

    PersonRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    List<Person> findAll() {
        return jdbc.sql(SELECT).query(PersonRepository::map).list();
    }

    Optional<Person> findById(long id) {
        return jdbc.sql(SELECT + " WHERE id = :id").param("id", id).query(PersonRepository::map).optional();
    }

    Person insert(PersonInput input) {
        KeyHolder keys = new GeneratedKeyHolder();
        jdbc.sql("INSERT INTO person (name, surname, date_of_birth, date_of_death)"
                        + " VALUES (:name, :surname, :birth, :death)")
                .param("name", input.getName())
                .param("surname", input.getSurname())
                .param("birth", input.getDateOfBirth())
                .param("death", input.getDateOfDeath(), java.sql.Types.DATE)
                .update(keys, "id");
        Number id = (Number) keys.getKeys().get("id");
        return toPerson(id.longValue(), input);
    }

    /** Full replacement; empty when no person has this id (never creates). */
    Optional<Person> update(long id, PersonInput input) {
        int rows = jdbc.sql("UPDATE person SET name = :name, surname = :surname, date_of_birth = :birth,"
                        + " date_of_death = :death WHERE id = :id")
                .param("name", input.getName())
                .param("surname", input.getSurname())
                .param("birth", input.getDateOfBirth())
                .param("death", input.getDateOfDeath(), java.sql.Types.DATE)
                .param("id", id)
                .update();
        return rows == 0 ? Optional.empty() : Optional.of(toPerson(id, input));
    }

    private static Person toPerson(long id, PersonInput input) {
        return new Person(id, input.getName(), input.getSurname(), input.getDateOfBirth(), input.getDateOfDeath());
    }

    private static Person map(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new Person(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getString("surname"),
                rs.getObject("date_of_birth", LocalDate.class),
                rs.getObject("date_of_death", LocalDate.class));
    }
}
