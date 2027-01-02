package com.farmsight.identity.farm;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class Farms {

  private final JdbcClient jdbc;

  Farms(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /** Version 1 has one farm, so everyone who signs up joins it. */
  public UUID farmForNewUsers() {
    return jdbc.sql("SELECT id FROM farms ORDER BY created_at, id LIMIT 1")
        .query(UUID.class)
        .single();
  }

  /** Until the transaction ends, others who want this lock must wait. */
  public void lock(UUID farmId) {
    jdbc.sql("SELECT id FROM farms WHERE id = :id FOR UPDATE")
        .param("id", farmId)
        .query(UUID.class)
        .single();
  }
}
