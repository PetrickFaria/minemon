package br.com.petrickfaria.minemon.pokec;

import java.util.UUID;

/** The trainer's read-only PokéC view of one individual. */
public record CapturedPokemon(UUID id, String species, String name, int level, int experienceHalfUnits,
                              float health, float maxHealth, boolean shiny, boolean stored, String behavior, String textureForm) {}
