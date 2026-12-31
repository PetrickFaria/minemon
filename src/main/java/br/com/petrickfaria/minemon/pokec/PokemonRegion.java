package br.com.petrickfaria.minemon.pokec;

import java.util.Arrays;

/** A species belongs to the region in which its National Dex entry debuted. */
public enum PokemonRegion {
    ALL("Todos", 0, Integer.MAX_VALUE),
    KANTO("Kanto", 1, 151),
    JOHTO("Johto", 152, 251),
    HOENN("Hoenn", 252, 386),
    SINNOH("Sinnoh", 387, 493),
    UNOVA("Unova", 494, 649),
    KALOS("Kalos", 650, 721),
    PALDEA("Paldea", 906, 1025);

    private final String label;
    private final int first;
    private final int last;

    PokemonRegion(String label, int first, int last) {
        this.label = label;
        this.first = first;
        this.last = last;
    }

    public String label() { return label; }

    public boolean contains(int number) { return number >= first && number <= last; }

    public static PokemonRegion debut(int nationalNumber) {
        return Arrays.stream(values()).filter(region -> region != ALL && region.contains(nationalNumber))
                .findFirst().orElse(ALL);
    }
}
