package com.testing.consumer.jpa;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "greeting")
public class Greeting {
  private String content;
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  public Greeting(String content) {
    this.content = content;
  }

  /**
   * JPA creates an entity through a constructor without parameters.
   */
  protected Greeting() {
  }

  public String getContent() {
    return content;
  }

  public Long getId() {
    return id;
  }
}
