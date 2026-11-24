package com.mahghuuuls.onlysomanypotions.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.World;
import org.junit.jupiter.api.Test;

class OsmpCommandTest {
    @Test
    void requiresPermissionLevelTwoAndDeniesNonOperators() {
        OsmpCommand command = new OsmpCommand();
        assertEquals(2, command.getRequiredPermissionLevel());

        ICommandSender nonOp = new StubSender(0);
        ICommandSender level1 = new StubSender(1);
        ICommandSender opLevel2 = new StubSender(2);

        assertFalse(command.checkPermission(null, nonOp));
        assertFalse(command.checkPermission(null, level1));
        assertTrue(command.checkPermission(null, opLevel2));
    }

    @Test
    void identifiesUsernameIndexForSelectors() {
        OsmpCommand command = new OsmpCommand();
        assertTrue(command.isUsernameIndex(new String[]{"inspect", "@a"}, 1));
        assertTrue(command.isUsernameIndex(new String[]{"resetcooldowns", "@a", "drinking"}, 1));
        assertFalse(command.isUsernameIndex(new String[]{"resetcooldowns", "drinking"}, 1));
        assertFalse(command.isUsernameIndex(new String[]{"inspect"}, 0));
    }

    private static final class StubSender implements ICommandSender {
        private final int permissionLevel;

        private StubSender(int permissionLevel) {
            this.permissionLevel = permissionLevel;
        }

        @Override
        public String getName() {
            return "Stub";
        }

        @Override
        public boolean canUseCommand(int permLevel, String commandName) {
            return this.permissionLevel >= permLevel;
        }

        @Override
        public World getEntityWorld() {
            return null;
        }

        @Override
        public MinecraftServer getServer() {
            return null;
        }

        @Override
        public void sendMessage(ITextComponent component) {
        }
    }
}
