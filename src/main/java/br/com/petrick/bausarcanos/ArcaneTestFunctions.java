package br.com.petrick.bausarcanos;

import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.gametest.ForgeGameTestHooks;
import net.minecraftforge.registries.DeferredRegister;

final class ArcaneTestFunctions {
    private ArcaneTestFunctions() {}

    static void register(BusGroup bus) {
        DeferredRegister<Consumer<GameTestHelper>> tests = DeferredRegister.create(Registries.TEST_FUNCTION, ArcaneMod.ID);
        for (Class<?> suite : new Class<?>[]{ArcaneGameTests.class, ChestSortGameTests.class, TerminalGameTests.class}) {
            ForgeGameTestHooks.gatherTests(suite, null)
                .forEach((id, test) -> tests.register(id.getPath(), () -> test.consumer()));
        }
        tests.register(bus);
    }
}
