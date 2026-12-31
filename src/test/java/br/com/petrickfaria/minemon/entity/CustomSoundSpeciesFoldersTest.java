package br.com.petrickfaria.minemon.entity;

import br.com.petrickfaria.minemon.sound.CustomSoundFolders;
import org.junit.Test;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.Assert.*;

public class CustomSoundSpeciesFoldersTest {
    @Test public void layoutUsesAllRegisteredCanonicalPokedexDefinitions() {
        Set<String> folders = new HashSet<>();
        var definitions = SpeciesDefinitions.ALL.values().stream()
                .sorted(java.util.Comparator.comparingInt(SpeciesDefinitions.Definition::nationalPokedexNumber)).toList();
        for (int i = 0; i < definitions.size(); i++) {
            var definition = definitions.get(i);
            if (i < 151) assertEquals(i + 1, definition.nationalPokedexNumber());
            assertTrue(folders.add(CustomSoundFolders.folderName(definition)));
        }
        assertEquals("001_Bulbasaur", CustomSoundFolders.folderName(definitions.get(0)));
        assertEquals("025_Pikachu", CustomSoundFolders.folderName(definitions.get(24)));
        assertEquals("092_Gastly", CustomSoundFolders.folderName(definitions.get(91)));
        assertEquals("151_Mew", CustomSoundFolders.folderName(definitions.get(150)));
        assertEquals("152_Chikorita", CustomSoundFolders.folderName(SpeciesDefinitions.get("chikorita")));
        assertEquals("250_Ho-Oh", CustomSoundFolders.folderName(SpeciesDefinitions.get("hooh")));
        assertEquals(SpeciesDefinitions.ALL.size(), folders.size());
    }
}
