package br.com.petrickfaria.minemon.gametest;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@net.neoforged.fml.common.EventBusSubscriber(modid="minemon_gen1")
public final class MinemonTests {
    private record Case(Identifier id, String batch, int timeout, Consumer<GameTestHelper> body) {}
    private static final List<Case> cases = new ArrayList<>();

    @FunctionalInterface interface Scenario { void run(GameTestHelper h) throws Exception; }
    private static void test(String namespace, String name, String batch, int ticks, Scenario body) {
        String filter = System.getProperty("minemon.testFilter","");
        if (!filter.isBlank() && !name.matches(filter)) return;
        // Scenarios that control world time cannot run in the same batch.
        if (batch.equals("default") && (bodyTimeSensitive(name))) batch = name;
        String group = System.getProperty("minemon.testNamespace","");
        if (group.isEmpty() || Arrays.asList(group.split(",")).contains(namespace))
            cases.add(new Case(Identifier.fromNamespaceAndPath(namespace,name),batch,ticks,h -> {
                try { body.run(h); }
                catch (AssertionError failure) { h.fail(failure.getMessage()); }
                catch (RuntimeException e) { throw e; }
                catch (Exception e) { throw new IllegalStateException(e); }
            }));
    }

    private static boolean bodyTimeSensitive(String name) {
        return name.matches(".*(night|sleep|dawn|daytime|nocturnal|midday|sunset|sunrise).*");
    }

    @SubscribeEvent public static void functions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, registry -> cases.forEach(c -> registry.register(c.id, c.body)));
    }

    @SubscribeEvent public static void tests(RegisterGameTestsEvent event) {
        Map<String, Holder<TestEnvironmentDefinition>> batches = new HashMap<>();
        for (Case c : cases) {
            var env = batches.computeIfAbsent(c.batch, b -> event.registerEnvironment(Identifier.fromNamespaceAndPath("minemon_gen1", b)));
            var arena = Identifier.fromNamespaceAndPath(c.id.getNamespace(), "test_arena");
            event.registerTest(c.id, new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, c.id),
                    new TestData<>(env, arena, c.timeout, 0, true, net.minecraft.world.level.block.Rotation.NONE,false,1,1,true)));
        }
    }

    static {
        for (String slug : java.util.List.of("blastoise","voltorb"))
            test("minemon_gen1","projectilemargin"+slug,"default",100,h -> CompanionTests.projectileMarginContact(h,slug));
        for (String slug : java.util.List.of("doduo","rhyhorn"))
            test("minemon_gen1","blockedretaliation"+slug,"default",200,h -> CompanionTests.blockedRetaliation(h,slug));
        test("minemon_gen1","wideledgesleep","default",160,h -> CompanionTests.wideLedgeSleep(h, "snorlax"));
        test("minemon_gen1","wideflyerledgesleep","night_ledge_flyer",160,h -> CompanionTests.wideLedgeSleep(h, "zapdos"));
        test("minemon_bottom","comparecatalog","catalog",1800,CatalogComparison::compare);
        test("minemon_gen1", "catalogcaptureandrelease", "catalog_capture", 200, PokecGameTests::catalogCaptureAndRelease);
        test("minemon_gen1", "johtoevolution", "johto_evolution", 200, PokecGameTests::johtoEvolutionRetainsOwnerAndProgress);
        for(int depth : new int[]{8,14,20})
            test("minemon_bottom","cycle"+depth,"cycle_"+depth,4600,h -> GyaradosCycles.run(h,depth));
        test("minemon_gen1", "uncommonleveltwocharmanderdealsexactlyfivepointsfortwentyhits", "pokemon_fixed_damage", 260, br.com.petrickfaria.minemon.entity.PokemonCombatGameTests::uncommonLevelTwoCharmanderDealsExactlyFivePointsForTwentyHits);
        test("minemon_bottom", "gyaradosfinishesrestbelowanalreadyreachedintegerwaternode", "followup_fractional_bottom", 1000, BottomNodeRegressionTests::gyaradosFinishesRestBelowAnAlreadyReachedIntegerWaterNode);
        test("minemon_bottom", "wildgyaradosdescendfromallfourinitialheadings", "followup_bottom_headings", 1000, BottomNodeRegressionTests::wildGyaradosDescendFromAllFourInitialHeadings);
        test("minemon_bottom", "gyaradosroutesaroundanoccupiedsleepcolumn", "followup_occupied_bottom", 1000, BottomNodeRegressionTests::gyaradosRoutesAroundAnOccupiedSleepColumn);
        test("minemon_bottom", "seatedgyaradoskeepssaferestpositionafterdawn", "followup_occupied_bottom_sit", 1000, BottomNodeRegressionTests::seatedGyaradosKeepsSafeRestPositionAfterDawn);
        test("minemon_damage", "uncommonleveltwocharmanderappliestwentynormalprojectilehitstozombie", "default", 6600, CharmanderZombieDamageGameTests::uncommonLevelTwoCharmanderAppliesTwentyNormalProjectileHitsToZombie);
        test("minemon_gen1", "wildretaliatesagainstplayer", "default", 300, CompanionTests::wildRetaliatesAgainstPlayer);
        test("minemon_gen1", "wildretaliatesagainstcreature", "default", 300, CompanionTests::wildRetaliatesAgainstCreature);
        test("minemon_gen1", "passiveuntilprovoked", "default", 100, CompanionTests::passiveUntilProvoked);
        test("minemon_gen1", "ownerprotectedandassisted", "default", 300, CompanionTests::ownerProtectedAndAssisted);
        test("minemon_gen1", "ownerdefense", "default", 300, CompanionTests::ownerDefense);
        test("minemon_gen1", "ownerdefensereachesfollowingsittingfreeandsleepingcompanions", "default", 300, CompanionTests::ownerDefenseReachesFollowingSittingFreeAndSleepingCompanions);
        test("minemon_gen1", "sittingcompanionattacksauthorizedtargetwithoutmoving", "default", 180, CompanionTests::sittingCompanionAttacksAuthorizedTargetWithoutMoving);
        test("minemon_gen1", "pidgeyattacksanddescendstoitscombatflightlimit", "default", 200, CompanionTests::pidgeyAttacksAndDescendsToItsCombatFlightLimit);
        test("minemon_gen1", "rangedcompanionrepositionsduringcooldownandfiresagaininrange", "default", 150, CompanionTests::rangedCompanionRepositionsDuringCooldownAndFiresAgainInRange);
        test("minemon_gen1", "charmanderretreatsandattackswhileanadvancingzombiepressuresit", "default", 180, CompanionTests::charmanderRetreatsAndAttacksWhileAnAdvancingZombiePressuresIt);
        test("minemon_gen1", "charmanderstopsatsafetyandresumeswhenzombiecloses", "default", 180, CompanionTests::charmanderStopsAtSafetyAndResumesWhenZombieCloses);
        test("minemon_gen1", "pidgeyretreatsafterattackingwithoutaflightdash", "default", 180, CompanionTests::pidgeyRetreatsAfterAttackingWithoutAFlightDash);
        test("minemon_gen1", "gastlyretreatsafterattackingwithoutaflightdash", "default", 180, CompanionTests::gastlyRetreatsAfterAttackingWithoutAFlightDash);
        test("minemon_gen1", "pidgeyreturnstoitsnaturalflightbandaftercombat", "default", 180, CompanionTests::pidgeyReturnsToItsNaturalFlightBandAfterCombat);
        test("minemon_gen1", "rangedcompanionattacksauthorizedspiderwithinrange", "default", 160, CompanionTests::rangedCompanionAttacksAuthorizedSpiderWithinRange);
        test("minemon_gen1", "retreatmatchesvanillaspiderdisplacement", "default", 100, CompanionTests::retreatMatchesVanillaSpiderDisplacement);
        test("minemon_gen1", "flyingretreatmatchesvanillaspiderdisplacement", "default", 100, CompanionTests::flyingRetreatMatchesVanillaSpiderDisplacement);
        test("minemon_gen1", "seatedabraretainsitslowernaturalcombathover", "default", 120, CompanionTests::seatedAbraRetainsItsLowerNaturalCombatHover);
        test("minemon_gen1", "abraretainsnaturalsubblockhoverduringandaftercombat", "default", 180, CompanionTests::abraRetainsNaturalSubBlockHoverDuringAndAfterCombat);
        test("minemon_gen1", "sitandpersistence", "default", 100, CompanionTests::sitAndPersistence);
        test("minemon_gen1", "sittingallowsgravityandusesthelatestteleportposition", "default", 120, CompanionTests::sittingAllowsGravityAndUsesTheLatestTeleportPosition);
        test("minemon_gen1", "rangedattackcooldownisexactlysixtyticks", "default", 80, CompanionTests::rangedAttackCooldownIsExactlySixtyTicks);
        test("minemon_gen1", "registeredspeciesspawnpersistandhaveeggs", "default", 100, CompanionTests::registeredSpeciesSpawnPersistAndHaveEggs);
        test("minemon_gen1", "bonetamingandsitcommands", "taming_bone", 100, CompanionTests::boneTamingAndSitCommands);
        test("minemon_gen1", "followsowner", "default", 300, CompanionTests::followsOwner);
        test("minemon_gen1", "creativeplayersremainprotected", "default", 100, CompanionTests::creativePlayersRemainProtected);
        test("minemon_gen1", "wildretaliatesagainstanotherminemon", "default", 180, CompanionTests::wildRetaliatesAgainstAnotherMinemon);
        test("minemon_gen1", "wildaggressionactuallyexpires", "default", 460, CompanionTests::wildAggressionActuallyExpires);
        test("minemon_gen1", "everyspawneggcreatesitsentity", "default", 100, CompanionTests::everySpawnEggCreatesItsEntity);
        test("minemon_gen1", "eggspawnedwildpokemondownsandpersistsinsteadofdying", "default", 100, CompanionTests::eggSpawnedWildPokemonDownsAndPersistsInsteadOfDying);
        test("minemon_gen1", "directplayerhitscommandownedpokemontofocuswildtarget", "default", 100, CompanionTests::directPlayerHitsCommandOwnedPokemonToFocusWildTarget);
        test("minemon_gen1", "playerdamagecapignoresweaponandattributedamage", "default", 100, CompanionTests::playerDamageCapIgnoresWeaponAndAttributeDamage);
        test("minemon_gen1", "playerdamagerulesdonotchangeforvanillamobsorownedpokemon", "default", 100, CompanionTests::playerDamageRulesDoNotChangeForVanillaMobsOrOwnedPokemon);
        test("minemon_gen1", "naturalencounterplayerhitsstayonehpandneverdowntheencounter", "default", 100, CompanionTests::naturalEncounterPlayerHitsStayOneHpAndNeverDownTheEncounter);
        test("minemon_gen1", "domesticatedpokemonregeneratesonehealthafter1200ticks", "default", 1240, CompanionTests::domesticatedPokemonRegeneratesOneHealthAfter1200Ticks);
        test("minemon_gen1", "airbornespeciesstayabovesurfaceandlandonlytosleep", "default", 420, CompanionTests::airborneSpeciesStayAboveSurfaceAndLandOnlyToSleep);
        test("minemon_gen1", "requestedbirdslandandholdtheirfoldedsleeppose", "night_landing", 1200, CompanionTests::requestedBirdsLandAndHoldTheirFoldedSleepPose);
        test("minemon_gen1", "sittingflyersleepsatnightandfollowcommandwakesit", "minemon_flyer_sit_night", 520, CompanionTests::sittingFlyerSleepsAtNightAndFollowCommandWakesIt);
        test("minemon_gen1", "airbornecombathitsgroundtargetswithoutlanding", "default", 420, CompanionTests::airborneCombatHitsGroundTargetsWithoutLanding);
        test("minemon_gen1", "sleepingflyerfindsdrylandinginsteadofdroppingintowater", "night_pond_landing", 520, CompanionTests::sleepingFlyerFindsDryLandingInsteadOfDroppingIntoWater);
        test("minemon_gen1", "flightclearanceuseswatersurfaceandignoresoverheadroof", "default", 40, CompanionTests::flightClearanceUsesWaterSurfaceAndIgnoresOverheadRoof);
        test("minemon_gen1", "flightclearanceusespartialcollisionsurfaces", "default", 40, CompanionTests::flightClearanceUsesPartialCollisionSurfaces);
        test("minemon_gen1", "electabuzzscaleandselectionboxshrinkproportionally", "default", 80, CompanionTests::electabuzzScaleAndSelectionBoxShrinkProportionally);
        test("minemon_gen1", "aquaticspeciesseekwaterandsurvivewithoutit", "default", 1300, CompanionTests::aquaticSpeciesSeekWaterAndSurviveWithoutIt);
        test("minemon_gen1", "airbornepokemonretaliatesagainstrealplayer", "default", 300, CompanionTests::airbornePokemonRetaliatesAgainstRealPlayer);
        test("minemon_gen1", "swimmingpokemonretaliatesagainstrealplayer", "default", 300, CompanionTests::swimmingPokemonRetaliatesAgainstRealPlayer);
        test("minemon_gen1", "nativegroundrunnerusesspontaneousrunonlyduringtravel", "default", 1000, CompanionTests::nativeGroundRunnerUsesSpontaneousRunOnlyDuringTravel);
        test("minemon_gen1", "createsfoldersfromnationaldex", "default", 30, CustomSoundTimerTests::createsFoldersFromNationalDex);
        test("minemon_gen1", "customsoundintervalsstaybetweenoneandfiveminutes", "custom_sound_intervals", 30, CustomSoundTimerTests::customSoundIntervalsStayBetweenOneAndFiveMinutes);
        test("minemon_gen1", "onlysuccessfulrecoveryorbreedingcantriggermanualsound", "custom_sound_recovery", 30, CustomSoundTimerTests::onlySuccessfulRecoveryOrBreedingCanTriggerManualSound);
        test("minemon_gen1", "flyeralternatestwoaltitudebandsandpausesforsleep", "default", 700, IndividualBehaviorTests::flyerAlternatesTwoAltitudeBandsAndPausesForSleep);
        test("minemon_gen1", "allmixedflierstakeoffchangealtitudeandlandwithoutteleport", "default", 1000, IndividualBehaviorTests::allMixedFliersTakeOffChangeAltitudeAndLandWithoutTeleport);
        test("minemon_gen1", "closeneighborsactuallyseparateandthenstop", "default", 250, IndividualBehaviorTests::closeNeighborsActuallySeparateAndThenStop);
        test("minemon_gen1", "visitordivessurfacesexitsandhonorslandcooldown", "default", 1200, IndividualBehaviorTests::visitorDivesSurfacesExitsAndHonorsLandCooldown);
        test("minemon_gen1", "permanentswimmersmoveunderwaterandsurfacespeciesfloat", "daytime_swimming", 320, IndividualBehaviorTests::permanentSwimmersMoveUnderwaterAndSurfaceSpeciesFloat);
        test("minemon_gen1", "freegoldeenkeepsnaturalswimmingbesidewildgoldeen", "daytime_swimming", 360, IndividualBehaviorTests::freeGoldeenKeepsNaturalSwimmingBesideWildGoldeen);
        test("minemon_gen1", "sleepinggoldeenremainsstableinwater", "night_aquatic_rest", 220, IndividualBehaviorTests::sleepingGoldeenRemainsStableInWater);
        test("minemon_gen1", "aquaticcontrolleractuallyascendsfromdeepwater", "deep_water_ascent", 300, IndividualBehaviorTests::aquaticControllerActuallyAscendsFromDeepWater);
        test("minemon_gen1", "aquaticseekerphysicallyreacheswaterbeyondninetyblocks", "long_range_water", 2600, IndividualBehaviorTests::aquaticSeekerPhysicallyReachesWaterBeyondNinetyBlocks);
        test("minemon_gen1", "seakingscaleandnaturalcyclestatepersist", "default", 60, IndividualBehaviorTests::seakingScaleAndNaturalCycleStatePersist);
        test("minemon_gen1", "requestedlargespeciesrenderscalesandselectionboxesmatch", "default", 60, IndividualBehaviorTests::requestedLargeSpeciesRenderScalesAndSelectionBoxesMatch);
        test("minemon_followup", "tenblockentryandnineblockreleasedonotchatter", "followup_free_boundary", 40, MovementSleepFollowupTests::tenBlockEntryAndNineBlockReleaseDoNotChatter);
        test("minemon_followup", "freegoldeenbelownearbytrainerneveracquiresfollowgoal", "followup_free_depth", 240, MovementSleepFollowupTests::freeGoldeenBelowNearbyTrainerNeverAcquiresFollowGoal);
        test("minemon_followup", "repeatedfreecommandpreservesactivereturnandreleasesinsideband", "followup_free_repeat", 500, MovementSleepFollowupTests::repeatedFreeCommandPreservesActiveReturnAndReleasesInsideBand);
        test("minemon_followup", "deepfreegoldeensleepswithoutownerreacquisition", "followup_free_sleep", 400, MovementSleepFollowupTests::deepFreeGoldeenSleepsWithoutOwnerReacquisition);
        test("minemon_followup", "seatedpidgeysleepsbesidewildgeodudeandsurvivesduplicatesit", "followup_pidgey_geodude", 700, MovementSleepFollowupTests::seatedPidgeySleepsBesideWildGeodudeAndSurvivesDuplicateSit);
        test("minemon_followup", "seatedpidgeyignoresunprovokedawakegeodudeatnight", "followup_pidgey_awake_rock", 500, MovementSleepFollowupTests::seatedPidgeyIgnoresUnprovokedAwakeGeodudeAtNight);
        test("minemon_followup", "freegyaradosreachessafebottombelowshoreowner", "followup_gyarados_free", 1000, MovementSleepFollowupTests::freeGyaradosReachesSafeBottomBelowShoreOwner);
        test("minemon_followup", "wildgyaradosreachessafebottom", "followup_gyarados_wild", 1000, MovementSleepFollowupTests::wildGyaradosReachesSafeBottom);
        test("minemon_followup", "seatedgyaradosreachessafebottom", "followup_gyarados_sit", 1000, MovementSleepFollowupTests::seatedGyaradosReachesSafeBottom);
        test("minemon_followup", "gyaradosdoesnotsleeponhazardousormissingsafebed", "followup_gyarados_unsafe", 300, MovementSleepFollowupTests::gyaradosDoesNotSleepOnHazardousOrMissingSafeBed);
        test("minemon_gen1", "followswithcontinuousmovementthenobeyssit", "natural_following", 500, NaturalFollowingGameTests::followsWithContinuousMovementThenObeysSit);
        test("minemon_gen1", "explicitfollowwakespokemonandoverridesnightsleep", "natural_following", 180, NaturalFollowingGameTests::explicitFollowWakesPokemonAndOverridesNightSleep);
        test("minemon_gen1", "landrestingflyerfindsdrygroundbeforestartingsleepoverwater", "night_landing_water", 700, NightAndSwimmingTests::landRestingFlyerFindsDryGroundBeforeStartingSleepOverWater);
        test("minemon_gen1", "nocturnalspeciessleepfrommiddayuntilnightandpausetheirroutine", "nocturnal_schedule", 800, NightAndSwimmingTests::nocturnalSpeciesSleepFromMiddayUntilNightAndPauseTheirRoutine);
        test("minemon_gen1", "aquaticnightrestkeepssurfaceandbottomroutinessafe", "night_aquatic", 1500, NightAndSwimmingTests::aquaticNightRestKeepsSurfaceAndBottomRoutinesSafe);
        test("minemon_gen1", "bottompreferringspeciesnavigateclosetothechanginglakefloor", "water_bottom", 900, NightAndSwimmingTests::bottomPreferringSpeciesNavigateCloseToTheChangingLakeFloor);
        test("minemon_gen1", "realnightlandinghoverwakeretaliationreturnanddawn", "night_mixed", 1000, NightAndSwimmingTests::realNightLandingHoverWakeRetaliationReturnAndDawn);
        test("minemon_gen1", "eeveelinesleepswakesretaliatesreturnsandwakesatdawn", "night_eevee_line", 2400, NightAndSwimmingTests::eeveeLineSleepsWakesRetaliatesReturnsAndWakesAtDawn);
        test("minemon_gen1", "nonaquaticcreatureescapestoreachableshore", "water_speed", 240, NightAndSwimmingTests::nonAquaticCreatureEscapesToReachableShore);
        test("minemon_gen1", "realplayertravelmatchesswimandquarterfasterescape", "water_speed_reference", 60, NightAndSwimmingTests::realPlayerTravelMatchesSwimAndQuarterFasterEscape);
        test("minemon_gen1", "pokecoinisregisteredstackableandcreative", "default", 100, PokeCoinGameTests::pokeCoinIsRegisteredStackableAndCreative);
        test("minemon_gen1", "terminalhaspairedtwoblockstate", "default", 200, PokecGameTests::terminalHasPairedTwoBlockState);
        test("minemon_gen1", "firstpokecuseoffersonepersistentstarteregg", "default", 200, PokecGameTests::firstPokecUseOffersOnePersistentStarterEgg);
        test("minemon_gen1", "starteregghatchesasanownedpokemon", "default", 120, PokecGameTests::starterEggHatchesAsAnOwnedPokemon);
        test("minemon_gen1", "wildlevelusestheaverageofactiveandstoredpokemon", "default", 180, PokecGameTests::wildLevelUsesTheAverageOfActiveAndStoredPokemon);
        test("minemon_gen1", "correctsoultypeunlocksbasespecies", "default", 200, PokecGameTests::correctSoulTypeUnlocksBaseSpecies);
        test("minemon_gen1", "stagedphysicalcoinschargeexactpriceanddonotduplicate", "default", 200, PokecGameTests::stagedPhysicalCoinsChargeExactPriceAndDoNotDuplicate);
        test("minemon_gen1", "stagedsoulsrequireprimarytypeandpersistonlyonconfirmation", "default", 200, PokecGameTests::stagedSoulsRequirePrimaryTypeAndPersistOnlyOnConfirmation);
        test("minemon_gen1", "stagedcoinsreturnwhenmenucloses", "default", 200, PokecGameTests::stagedCoinsReturnWhenMenuCloses);
        test("minemon_gen1", "lockedevolutionrejectseverypokecdeposit", "default", 200, PokecGameTests::lockedEvolutionRejectsEveryPokecDeposit);
        test("minemon_gen1", "evolutionunlockisownerandedgebound", "default", 200, PokecGameTests::evolutionUnlockIsOwnerAndEdgeBound);
        test("minemon_gen1", "pokeballcapturesonlyownersandrestorespokemondata", "default", 200, PokecGameTests::pokeballCapturesOnlyOwnersAndRestoresPokemonData);
        test("minemon_gen1", "pokeballsstoresleepinganddefeatedownedpokemonwithouthealing", "default", 100, PokecGameTests::pokeballsStoreSleepingAndDefeatedOwnedPokemonWithoutHealing);
        test("minemon_gen1", "trainerlimitandballidentity", "default", 200, PokecGameTests::trainerLimitAndBallIdentity);
        test("minemon_gen1", "creativetrashfreesstartercapacity", "default", 100, PokecGameTests::creativeTrashFreesStarterCapacity);
        test("minemon_gen1", "recoverlostballwithoutduplicatingpokemon", "default", 100, PokecGameTests::recoverLostBallWithoutDuplicatingPokemon);
        if (net.neoforged.fml.ModList.get().isLoaded("residenciasaldeoes")) {
            test("minemon_gen1", "kraftcityaquarist", "default", 200, PokecGameTests::kraftCityAquarist);
            if ("kraftcitystoreforrestart".equals(System.getProperty("minemon.testFilter")))
                test("minemon_gen1", "kraftcitystoreforrestart", "default", 200, PokecGameTests::kraftCityStoreForRestart);
            test("minemon_gen1", "kraftcitymodentity", "default", 200, PokecGameTests::kraftCityModEntity);
        }
        test("minemon_gen1", "masterballstoresandrestoresserializablewildmobs", "default", 200, PokecGameTests::masterBallStoresAndRestoresSerializableWildMobs);
        test("minemon_gen1", "pokecconversionrequiresconfirmationandconsumestokenonce", "default", 200, PokecGameTests::pokecConversionRequiresConfirmationAndConsumesTokenOnce);
        test("minemon_gen1", "pokecplayerinventoryquickmoveusesvanillarangeswithoutduplication", "default", 200, PokecGameTests::pokecPlayerInventoryQuickMoveUsesVanillaRangesWithoutDuplication);
        test("minemon_gen1", "terminalslotssupportvanillaclicksandpartialspeciesdeposits", "refinement_stats", 200, PokecGameTests::terminalSlotsSupportVanillaClicksAndPartialSpeciesDeposits);
        test("minemon_gen1", "terminalpurchaseresultchargesonceandreturnsunspentpayment", "refinement_stats", 200, PokecGameTests::terminalPurchaseResultChargesOnceAndReturnsUnspentPayment);
        test("minemon_gen1", "terminalreleasekeepsbothballtypesandrejectsspenttokens", "refinement_stats", 200, PokecGameTests::terminalReleaseKeepsBothBallTypesAndRejectsSpentTokens);
        test("minemon_gen1", "companiononlyattacksthewildtargetitsownerhits", "default", 200, PokecGameTests::companionOnlyAttacksTheWildTargetItsOwnerHits);
        test("minemon_gen1", "defeatedwildcanbelootedbyonedirectleftclick", "default", 200, PokecGameTests::defeatedWildCanBeLootedByOneDirectLeftClick);
        test("minemon_gen1", "spawneggencountercreditslethalblowtocompanion", "default", 200, PokecGameTests::spawnEggEncounterCreditsLethalBlowToCompanion);
        test("minemon_gen1", "masterballstoreswildencounterwithoutdomesticatingit", "default", 200, PokecGameTests::masterBallStoresWildEncounterWithoutDomesticatingIt);
        test("minemon_gen1", "ordinarymobkillawardscompanionandtrainerexperienceonce", "default", 120, PokecGameTests::ordinaryMobKillAwardsCompanionAndTrainerExperienceOnce);
        test("minemon_gen1", "encountercapsmatchrequestedlimits", "default", 120, PokecGameTests::encounterCapsMatchRequestedLimits);
        test("minemon_gen1", "capturecommitsonlyaftertheballanimationcompletes", "default", 120, PokecGameTests::captureCommitsOnlyAfterTheBallAnimationCompletes);
        test("minemon_gen1", "captureitemsconsumetheinteractionbeforethepokemonmenu", "default", 160, PokemonManagementGameTests::captureItemsConsumeTheInteractionBeforeThePokemonMenu);
        test("minemon_gen1", "ownedpokemonopensitsownstatusmenuandfollowsitcommandswork", "default", 160, PokemonManagementGameTests::ownedPokemonOpensItsOwnStatusMenuAndFollowSitCommandsWork);
        test("minemon_gen1", "exposedzombiehitboxcanbeshotoverfencebutnotthroughsolidwall", "default", 140, PokemonManagementGameTests::exposedZombieHitboxCanBeShotOverFenceButNotThroughSolidWall);
        test("minemon_gen1", "perceptionacquirestargetwhosehitboxcrossestherangeboundary", "default", 100, PokemonManagementGameTests::perceptionAcquiresTargetWhoseHitboxCrossesTheRangeBoundary);
        test("minemon_gen1", "companionxpusesmobrewardandisgrantedonlyonce", "default", 180, PokemonManagementGameTests::companionXPUsesMobRewardAndIsGrantedOnlyOnce);
        test("minemon_gen1", "companionxpuseslastvalidhitandtenpercentparticipationshares", "default", 160, PokemonManagementGameTests::companionXPUsesLastValidHitAndTenPercentParticipationShares);
        test("minemon_gen1", "wildpokemonhalfxpaccumulatesandpersistsacrossentityreload", "default", 220, PokemonManagementGameTests::wildPokemonHalfXpAccumulatesAndPersistsAcrossEntityReload);
        test("minemon_gen1", "companionrangescaleslinearlyandphysicalattacksaredisabled", "default", 80, PokemonManagementGameTests::companionRangeScalesLinearlyAndPhysicalAttacksAreDisabled);
        test("minemon_gen1", "seatedlevelonecharmandercanfirethroughitsfifthblockonly", "default", 100, PokemonManagementGameTests::seatedLevelOneCharmanderCanFireThroughItsFifthBlockOnly);
        test("minemon_gen1", "focusedtargetcanleaveandreenterperceptionbeforethefifteensecondtimeout", "default", 760, PokemonManagementGameTests::focusedTargetCanLeaveAndReenterPerceptionBeforeTheFifteenSecondTimeout);
        test("minemon_gen1", "wildpokemondoesnotabandonacombatwithadomesticatedpokemon", "default", 480, PokemonManagementGameTests::wildPokemonDoesNotAbandonACombatWithADomesticatedPokemon);
        test("minemon_gen1", "sittingpokemonretaliatesonlywithauthorizationandstaysatitsanchor", "default", 220, PokemonManagementGameTests::sittingPokemonRetaliatesOnlyWithAuthorizationAndStaysAtItsAnchor);
        test("minemon_gen1", "sittingpokemonusesonlyrangedattackswithoutsteppingforward", "default", 140, PokemonManagementGameTests::sittingPokemonUsesOnlyRangedAttacksWithoutSteppingForward);
        test("minemon_gen1", "evolutionpreservesownerxpandblacklistandunlocksthenextspecies", "default", 220, PokemonManagementGameTests::evolutionPreservesOwnerXPAndBlacklistAndUnlocksTheNextSpecies);
        test("minemon_gen1", "blacklistdefaultstohostileshonorschangesandpreservesallyprotections", "default", 220, PokemonManagementGameTests::blacklistDefaultsToHostilesHonorsChangesAndPreservesAllyProtections);
        test("minemon_gen1", "blacklistmakesselectedentitiespreventivecombattargets", "default", 200, PokemonManagementGameTests::blacklistMakesSelectedEntitiesPreventiveCombatTargets);
        test("minemon_gen1", "chanseyhealsonlythemostinjuredownedpokemonandusesitslevelcooldown", "default", 180, PokemonManagementGameTests::chanseyHealsOnlyTheMostInjuredOwnedPokemonAndUsesItsLevelCooldown);
        test("minemon_gen1", "wildpokemonremainneutraluntilattacked", "default", 160, PokemonManagementGameTests::wildPokemonRemainNeutralUntilAttacked);
        test("minemon_gen1", "allseventeentreatitemsandmoderntypeoverrides", "default", 100, PokemonTreatGameTests::allSeventeenTreatItemsAndModernTypeOverrides);
        test("minemon_gen1", "compatiblegrasstreattamesandbonedoesnot", "taming_treat", 100, PokemonTreatGameTests::compatibleGrassTreatTamesAndBoneDoesNot);
        test("minemon_gen1", "treathealsonlycompatibleownedpokemonandconsumesone", "default", 100, PokemonTreatGameTests::treatHealsOnlyCompatibleOwnedPokemonAndConsumesOne);
        test("minemon_gen1", "fullhealthtreatstartsbreedingwithoutconsumingincreative", "default", 100, PokemonTreatGameTests::fullHealthTreatStartsBreedingWithoutConsumingInCreative);
        test("minemon_gen1", "breedwithoneactivepokemon", "stored_breeding", 150, PokemonTreatGameTests::breedWithOneActivePokemon);
        test("minemon_gen1", "successfulbreedingcreatesoneownedincubatingeggwithcooldown", "default", 100, PokemonTreatGameTests::successfulBreedingCreatesOneOwnedIncubatingEggWithCooldown);
        test("minemon_gen1", "differentownersandmythicalscannotbreed", "default", 100, PokemonTreatGameTests::differentOwnersAndMythicalsCannotBreed);
        test("minemon_gen1", "levelattributespersistwithouthealingorduplicating", "refinement_stats", 40, RefinementGameTests::levelAttributesPersistWithoutHealingOrDuplicating);
        test("minemon_gen1", "submergedsleepkeepsdepthandsurfacesleepsinkstwoblocks", "refinement_water_sleep", 2000, RefinementGameTests::submergedSleepKeepsDepthAndSurfaceSleepSinksTwoBlocks);
        test("minemon_gen1", "eggaccentissavedandreloaded", "refinement_egg", 40, RefinementGameTests::eggAccentIsSavedAndReloaded);
        test("minemon_gen1", "firstlevelchallengeandcompletedtradepersist", "default", 100, RocketChallengeGameTests::firstLevelChallengeAndCompletedTradePersist);
        test("minemon_gen1", "alltenrocketlevelsuseexactspeciesstatsandtradethresholds", "default", 3000, RocketChallengeGameTests::allTenRocketLevelsUseExactSpeciesStatsAndTradeThresholds);
        test("minemon_gen1", "adultunemployedvillagerclaimsrocketworkstationnaturally", "rocket_natural", 500, RocketProfessionGameTests::adultUnemployedVillagerClaimsRocketWorkstationNaturally);
        test("minemon_gen1", "onestationisnotclaimedbytwovillagers", "rocket_single_station", 500, RocketProfessionGameTests::oneStationIsNotClaimedByTwoVillagers);
        test("minemon_gen1", "removingrocketblockreleasesthevanillajobsitememory", "rocket_removal", 1000, RocketProfessionGameTests::removingRocketBlockReleasesTheVanillaJobSiteMemory);
        test("minemon_gen1", "existingprofessionsbabiesandnitwitsarenotconverted", "rocket_exclusions", 150, RocketProfessionGameTests::existingProfessionsBabiesAndNitwitsAreNotConverted);
        test("minemon_gen1", "inaccessiblerocketblockisnotclaimed", "rocket_inaccessible", 400, RocketProfessionGameTests::inaccessibleRocketBlockIsNotClaimed);
        test("minemon_gen1", "rocketblockprofessionandpoiareregistered", "default", 30, RocketProfessionGameTests::rocketBlockProfessionAndPoiAreRegistered);
        test("minemon_shore", "squirtlecrossesflushbankwithitsactualfollowgoal", "followup_shore_flat", 800, ShoreRecoveryFollowupTests::squirtleCrossesFlushBankWithItsActualFollowGoal);
        test("minemon_shore", "psyduckcrossesraisedbankwithitsactualfollowgoal", "followup_shore_step", 800, ShoreRecoveryFollowupTests::psyduckCrossesRaisedBankWithItsActualFollowGoal);
        test("minemon_shore", "squirtlecrossesslabbankwithitsactualfollowgoal", "followup_shore_slab", 800, ShoreRecoveryFollowupTests::squirtleCrossesSlabBankWithItsActualFollowGoal);
        test("minemon_shore", "squirtleuseslateralopeninginsteadofpressingagainsthighwall", "followup_shore_detour", 1200, ShoreRecoveryFollowupTests::squirtleUsesLateralOpeningInsteadOfPressingAgainstHighWall);
        test("minemon_shore", "psyduckrecoverswheninitiallyblockedpassageopens", "followup_shore_open", 1200, ShoreRecoveryFollowupTests::psyduckRecoversWhenInitiallyBlockedPassageOpens);
        test("minemon_shore", "inaccessiblewallreleasesfreeroutinewithoutcrossingblocks", "followup_shore_impossible", 500, ShoreRecoveryFollowupTests::inaccessibleWallReleasesFreeRoutineWithoutCrossingBlocks);
        test("minemon_shore", "permanentswimmerdoesnotgainlandtraversalwhenownerisunreachable", "followup_shore_permanent", 500, ShoreRecoveryFollowupTests::permanentSwimmerDoesNotGainLandTraversalWhenOwnerIsUnreachable);
        test("minemon_gen1", "spawnclockstartsatunlockpauseswhendisabledandisindependentperplayer", "six_spawn_progression", 40, SixIngameCorrectionGameTests::spawnClockStartsAtUnlockPausesWhenDisabledAndIsIndependentPerPlayer);
        test("minemon_gen1", "freelandcompanionreturnsthenreleasesnaturalmovement", "six_free_return_land", 650, SixIngameCorrectionGameTests::freeLandCompanionReturnsThenReleasesNaturalMovement);
        test("minemon_gen1", "freeswimmerreturnsthroughwaterwithoutteleport", "six_free_return_water", 650, SixIngameCorrectionGameTests::freeSwimmerReturnsThroughWaterWithoutTeleport);
        test("minemon_gen1", "freeflyerreturnsthroughairwithoutteleport", "six_free_return_air", 650, SixIngameCorrectionGameTests::freeFlyerReturnsThroughAirWithoutTeleport);
        test("minemon_gen1", "sleepingfreeswimmerreturnsoutsidebandthenresumesnightrest", "six_free_return_night", 900, SixIngameCorrectionGameTests::sleepingFreeSwimmerReturnsOutsideBandThenResumesNightRest);
        test("minemon_gen1", "amphibiancrossesflushbankinbothdirections", "six_shore", 650, SixIngameCorrectionGameTests::amphibianCrossesFlushBankInBothDirections);
        test("minemon_gen1", "amphibiancrossesraisedbankinbothdirections", "six_shore", 650, SixIngameCorrectionGameTests::amphibianCrossesRaisedBankInBothDirections);
        test("minemon_gen1", "amphibiancrossesslabbankinbothdirections", "six_shore", 650, SixIngameCorrectionGameTests::amphibianCrossesSlabBankInBothDirections);
        test("minemon_navigation", "inaccessibleneighborwatermustnotdisplacereachabledistantpond", "followup_inaccessible_neighbor_water", 2600, WaterSearchRegressionTests::inaccessibleNeighborWaterMustNotDisplaceReachableDistantPond);
    }
}
