package com.mahghuuuls.onlysomanypotions.command;

import com.mahghuuuls.onlysomanypotions.config.GameplayConfig;
import com.mahghuuuls.onlysomanypotions.config.GameplaySettings;
import com.mahghuuuls.onlysomanypotions.diagnostic.DiagnosticLogger;
import com.mahghuuuls.onlysomanypotions.server.PlayerPotionStateManager;
import com.mahghuuuls.onlysomanypotions.state.CooldownType;
import com.mahghuuuls.onlysomanypotions.state.PlayerRestrictionState;
import com.mahghuuuls.onlysomanypotions.state.PotionContribution;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

/**
 * Operator command (/osmp inspect | /osmp resetcooldowns) for inspecting active potion slots,
 * cooldowns, and mana integration state, and resetting cooldowns during testing.
 */
public final class OsmpCommand extends CommandBase {
    @Override
    public String getName() {
        return "osmp";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/osmp inspect [player] | /osmp resetcooldowns [player] [all|drinking|healing|mana]";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length < 1) {
            throw new WrongUsageException(getUsage(sender));
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if ("inspect".equals(sub)) {
            EntityPlayerMP target = args.length >= 2 ? getPlayer(server, sender, args[1]) : getCommandSenderAsPlayer(sender);
            executeInspect(sender, target);
            return;
        }
        if ("resetcooldowns".equals(sub)) {
            EntityPlayerMP target;
            String scope = "all";
            if (args.length == 1) {
                target = getCommandSenderAsPlayer(sender);
            } else if (args.length == 2) {
                if (isCooldownScope(args[1])) {
                    target = getCommandSenderAsPlayer(sender);
                    scope = args[1].toLowerCase(Locale.ROOT);
                } else {
                    target = getPlayer(server, sender, args[1]);
                }
            } else {
                target = getPlayer(server, sender, args[1]);
                scope = args[2].toLowerCase(Locale.ROOT);
            }
            executeResetCooldowns(sender, target, scope);
            return;
        }
        throw new WrongUsageException(getUsage(sender));
    }

    private static boolean isCooldownScope(String value) {
        String lower = value.toLowerCase(Locale.ROOT);
        return "all".equals(lower) || CooldownType.fromKey(lower) != null;
    }

    private static void executeInspect(ICommandSender sender, EntityPlayerMP target) {
        long now = PlayerPotionStateManager.nowEpochMs();
        GameplaySettings settings = GameplayConfig.get();
        PlayerRestrictionState state = PlayerPotionStateManager.getOrLoad(target);

        int occupied = state.getAllowanceState().getOccupiedCount();
        String capStatus = settings.isEffectCapEnabled()
                ? occupied + "/" + settings.getMaxCountedEffects()
                : occupied + " (cap disabled)";
        sender.sendMessage(new TextComponentString("[OSMP] Player: " + target.getName() + " | Potion Slots: " + capStatus));

        List<PotionContribution> contributions = state.getAllowanceState().getContributionsList();
        if (contributions.isEmpty()) {
            sender.sendMessage(new TextComponentString("[OSMP] Contributions: none"));
        } else {
            StringBuilder sb = new StringBuilder("[OSMP] Contributions: ");
            for (int i = 0; i < contributions.size(); i++) {
                if (i > 0) {
                    sb.append(", ");
                }
                PotionContribution c = contributions.get(i);
                sb.append(c.getEffectId())
                        .append(" (")
                        .append(c.getRemainingTicks())
                        .append("t / ")
                        .append(String.format(Locale.ROOT, "%.1fs", c.getRemainingTicks() / 20.0))
                        .append(")");
            }
            sender.sendMessage(new TextComponentString(sb.toString()));
        }

        sender.sendMessage(new TextComponentString(
                "[OSMP] Cooldowns: drinking=" + formatCooldown(state.getCooldownState().getRemainingMs(CooldownType.DRINKING, now))
                        + ", healing=" + formatCooldown(state.getCooldownState().getRemainingMs(CooldownType.HEALING, now))
                        + ", mana=" + formatCooldown(state.getCooldownState().getRemainingMs(CooldownType.MANA, now))
        ));

        String activeItemsSummary;
        if (!settings.isWizardryManaIntegration()) {
            activeItemsSummary = "disabled";
        } else {
            List<String> resolvedMana = new ArrayList<>();
            for (String id : settings.getSupportedManaConsumables()) {
                if (ForgeRegistries.ITEMS.getValue(new ResourceLocation(id)) != null) {
                    resolvedMana.add(id);
                }
            }
            activeItemsSummary = resolvedMana.isEmpty() ? "none" : String.join(", ", resolvedMana);
        }
        sender.sendMessage(new TextComponentString(
                "[OSMP] Mana integration: enabled=" + settings.isWizardryManaIntegration()
                        + ", activeItems=" + activeItemsSummary
        ));
    }

    private void executeResetCooldowns(ICommandSender sender, EntityPlayerMP target, String scope) throws CommandException {
        long now = PlayerPotionStateManager.nowEpochMs();
        PlayerRestrictionState state = PlayerPotionStateManager.getOrLoad(target);
        if ("all".equals(scope)) {
            state.getCooldownState().clearAll();
        } else {
            CooldownType type = CooldownType.fromKey(scope);
            if (type == null) {
                throw new WrongUsageException(getUsage(sender));
            }
            state.getCooldownState().clear(type);
        }
        PlayerPotionStateManager.persistAndSync(target, state, now);
        DiagnosticLogger.logTransition(target.getName(), "COMMAND_RESET_COOLDOWNS", "scope=" + scope + " by=" + sender.getName());
        sender.sendMessage(new TextComponentString("[OSMP] Reset cooldowns (" + scope + ") for " + target.getName() + "."));
    }

    private static String formatCooldown(long remainingMs) {
        if (remainingMs <= 0L) {
            return "inactive";
        }
        return String.format(Locale.ROOT, "%.1fs (%dms)", remainingMs / 1000.0, remainingMs);
    }

    @Override
    public boolean isUsernameIndex(String[] args, int index) {
        if (index != 1 || args.length < 2) {
            return false;
        }
        if ("inspect".equalsIgnoreCase(args[0])) {
            return true;
        }
        return "resetcooldowns".equalsIgnoreCase(args[0]) && !isCooldownScope(args[1]);
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos targetPos) {
        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(args, Arrays.asList("inspect", "resetcooldowns"));
        }
        if (args.length == 2) {
            return getListOfStringsMatchingLastWord(args, server.getOnlinePlayerNames());
        }
        if (args.length == 3 && "resetcooldowns".equalsIgnoreCase(args[0])) {
            return getListOfStringsMatchingLastWord(args, Arrays.asList("all", "drinking", "healing", "mana"));
        }
        return Collections.emptyList();
    }
}
