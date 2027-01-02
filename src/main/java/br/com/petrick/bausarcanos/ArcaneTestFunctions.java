package br.com.petrick.bausarcanos;

import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

final class ArcaneTestFunctions {
    private ArcaneTestFunctions() {}

    static void register(IEventBus bus) {
        DeferredRegister<Consumer<GameTestHelper>> tests = DeferredRegister.create(Registries.TEST_FUNCTION, ArcaneMod.ID);
        tests.register("rejects_overflow", () -> ArcaneGameTests::rejectsOverflow);
        tests.register("compacts_without_loss", () -> ArcaneGameTests::compactsWithoutLoss);
        tests.register("swaps_gem_atomically", () -> ArcaneGameTests::swapsGemAtomically);
        tests.register("ender_channels_persist", () -> ArcaneGameTests::enderChannelsPersist);
        tests.register("scroll_last_row", () -> ArcaneGameTests::scrollLastRow);
        tests.register("legacy_count_survives_menu_sync", () -> ArcaneGameTests::legacyCountSurvivesMenuSync);
        tests.register("light_variants_and_gem_changes", () -> ArcaneGameTests::lightVariantsAndGemChanges);
        tests.register("real_block_light_and_opening", () -> ArcaneGameTests::realBlockLightAndOpening);
        tests.register("channel_cycle_preserves_contents", () -> ArcaneGameTests::channelCyclePreservesContents);
        tests.register("gui_visual_bounds", () -> ArcaneGameTests::guiVisualBounds);
        tests.register("lid_motion_opens_up", () -> ArcaneGameTests::lidMotionOpensUp);
        tests.register("gem_recipe_progression", () -> ArcaneGameTests::gemRecipeProgression);
        tests.register("registered_ids_remain_compatible", () -> ArcaneGameTests::registeredIdsRemainCompatible);
        tests.register("chest_menu_contract", () -> helper -> {
            try {
                ChestSortGameTests.chestMenuContract(helper);
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException("StackPack contract check failed", error);
            }
        });
        tests.register("topology_uses_faces_and_radius", () -> TerminalGameTests::topologyUsesFacesAndRadius);
        tests.register("connector_preserves_neighbor_faces", () -> TerminalGameTests::connectorPreservesNeighborFaces);
        tests.register("terminal_requires_front_and_drops", () -> TerminalGameTests::terminalRequiresFrontAndDrops);
        tests.register("groups_exact_stacks_and_sorts", () -> TerminalGameTests::groupsExactStacksAndSorts);
        tests.register("pagination_and_packet_round_trip", () -> TerminalGameTests::paginationAndPacketRoundTrip);
        tests.register("two_viewers_and_partial_transfers", () -> TerminalGameTests::twoViewersAndPartialTransfers);
        tests.register("shift_click_prefers_existing_stacks", () -> TerminalGameTests::shiftClickPrefersExistingStacks);
        tests.register("shift_withdraw_with_stackpack", () -> TerminalGameTests::shiftWithdrawWithStackpack);
        tests.register("ender_channels_stay_private_and_deduplicate", () -> TerminalGameTests::enderChannelsStayPrivateAndDeduplicate);
        tests.register("reinstall_and_persist_large_stacks", () -> TerminalGameTests::reinstallAndPersistLargeStacks);
        tests.register("copper_chest_integrates_with_storage", () -> TerminalGameTests::copperChestIntegratesWithStorage);
        tests.register("terminal_crafts_and_returns_output_to_network", () -> TerminalGameTests::terminalCraftsAndReturnsOutputToNetwork);
        tests.register("crafting_returns_vanilla_remainders", () -> TerminalGameTests::craftingReturnsVanillaRemainders);
        tests.register("crafting_grids_persist_and_stay_private", () -> TerminalGameTests::craftingGridsPersistAndStayPrivate);
        tests.register("breaking_panel_drops_private_grids_once", () -> TerminalGameTests::breakingPanelDropsPrivateGridsOnce);
        tests.register("breaking_connector_drops_private_grids_once", () -> TerminalGameTests::breakingConnectorDropsPrivateGridsOnce);
        tests.register("breaking_panel_respects_block_drops_rule", () -> TerminalGameTests::breakingPanelRespectsBlockDropsRule);
        tests.register("manual_craft_uses_network_and_player_items", () -> TerminalGameTests::manualCraftUsesNetworkAndPlayerItems);
        tests.register("shift_right_populates_crafting_and_full_result_stays", () -> TerminalGameTests::shiftRightPopulatesCraftingAndFullResultStays);
        tests.register("new_recipes_match_specified_patterns", () -> TerminalGameTests::newRecipesMatchSpecifiedPatterns);
        tests.register("transactional_automation_preserves_legacy_stacks", () -> ArcaneGameTests::transactionalAutomationPreservesLegacyStacks);
        tests.register(bus);
    }
}
