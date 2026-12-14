package com.chesswithmob.interaction;

import com.chesswithmob.chess.engine.Difficulty;
import com.chesswithmob.config.ChessConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * The prize for beating a mob: items rolled from that mob's own loot table (a cow gives leather and beef, a zombie
 * rotten flesh, ...), as if the player had defeated it. Stronger opponents are worth more rolls. Mobs without a loot
 * table (villagers, for example) hand over a configurable fallback item instead.
 */
public final class GiftGiver {
    private GiftGiver() {}

    public static void give(ServerLevel level, Mob mob, ServerPlayer player, Difficulty difficulty) {
        List<ItemStack> gifts = roll(level, mob, player, difficulty);
        Vec3 from = new Vec3(mob.getX(), mob.getY() + mob.getBbHeight() * 0.6, mob.getZ());
        Vec3 dir = player.getEyePosition().subtract(from);
        dir = dir.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : dir.normalize();
        for (ItemStack stack : gifts) {
            if (stack.isEmpty()) continue;
            ItemEntity item = new ItemEntity(level, from.x, from.y, from.z, stack, dir.x * 0.25, 0.18, dir.z * 0.25);
            item.setPickUpDelay(20);
            level.addFreshEntity(item);
        }
        ExperienceOrb.award(level, from, 3 + difficulty.ordinal() * 3);
        mob.swing(InteractionHand.MAIN_HAND);
        level.playSound(null, mob.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 0.8F, 1.2F);
        player.displayClientMessage(Component.translatable("message.chesswithmob.gift", mob.getDisplayName()), true);
    }

    static List<ItemStack> roll(ServerLevel level, Mob mob, ServerPlayer player, Difficulty difficulty) {
        int rolls = 1 + (ChessConfig.giftBonusRolls() ? difficulty.ordinal() / 2 : 0);
        LootTable table = level.getServer().reloadableRegistries().getLootTable(mob.getLootTable());
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < rolls; i++) {
            LootParams params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.THIS_ENTITY, mob)
                    .withParameter(LootContextParams.ORIGIN, mob.position())
                    .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().playerAttack(player))
                    .withOptionalParameter(LootContextParams.ATTACKING_ENTITY, player)
                    .withOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, player)
                    .withOptionalParameter(LootContextParams.LAST_DAMAGE_PLAYER, player)
                    .withLuck(player.getLuck())
                    .create(LootContextParamSets.ENTITY);
            out.addAll(table.getRandomItems(params));
        }
        out.removeIf(ItemStack::isEmpty);
        if (out.isEmpty()) {
            ResourceLocation id = ResourceLocation.tryParse(ChessConfig.giftFallbackItem());
            ItemStack fallback = id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(id), 1 + difficulty.ordinal());
            if (!fallback.isEmpty()) out.add(fallback);
        }
        return out;
    }
}
