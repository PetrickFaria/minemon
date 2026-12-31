package br.com.petrickfaria.minemon.entity;

import net.minecraft.resources.Identifier;
import org.junit.Test;
import static org.junit.Assert.*;

public class MobTargetCategoriesTest {
    @Test public void registryNamespaceMapsToTheRequestedSourceGroups() {
        assertEquals(MobTargetCategories.Origin.VANILLA, MobTargetCategories.origin(Identifier.fromNamespaceAndPath("minecraft", "cow")));
        assertEquals(MobTargetCategories.Origin.MINEMON, MobTargetCategories.origin(Identifier.fromNamespaceAndPath("minemon", "pikachu")));
        // This repository's Forge mod id is minemon_gen1; its registered species
        // must still appear in the user-facing Minemon source filter.
        assertEquals(MobTargetCategories.Origin.MINEMON, MobTargetCategories.origin(Identifier.fromNamespaceAndPath("minemon_gen1", "pikachu")));
        assertEquals(MobTargetCategories.Origin.MODS, MobTargetCategories.origin(Identifier.fromNamespaceAndPath("examplemod", "mob")));
    }

    @Test public void knownSpeciesUseTheirNationalDexNumberAndUnknownIdsRemainStable() {
        Identifier bulbasaur = Identifier.fromNamespaceAndPath("minemon_gen1", "bulbasaur");
        Identifier pikachu = Identifier.fromNamespaceAndPath("minemon_gen1", "pikachu");
        Identifier mew = Identifier.fromNamespaceAndPath("minemon_gen1", "mew");
        assertEquals(1, MobTargetCategories.nationalDexNumber(bulbasaur));
        assertEquals(25, MobTargetCategories.nationalDexNumber(pikachu));
        assertEquals(151, MobTargetCategories.nationalDexNumber(mew));
        assertEquals(-1, MobTargetCategories.nationalDexNumber(Identifier.fromNamespaceAndPath("minecraft", "pikachu")));
        assertTrue(MobTargetCategories.numericIdOrder().compare(bulbasaur, pikachu) < 0);
        assertTrue(MobTargetCategories.numericIdOrder().compare(pikachu, mew) < 0);
        assertTrue(MobTargetCategories.numericIdOrder().compare(
                Identifier.fromNamespaceAndPath("alpha", "mob"), Identifier.fromNamespaceAndPath("zeta", "mob")) < 0);
    }
}
