package com.onemanager.item;

import com.onemanager.data.CharacterWorldData;
import com.onemanager.data.RebirthMode;
import com.onemanager.network.NetworkHandler;
import com.onemanager.network.OpenRebirthScreenS2CPacket;
import com.onemanager.network.SyncAllCharactersPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Новая Судьба: полный новый старт (сброс персонажа, предков, профессий, денег, марок, инвентаря и фракции).
 */
public class NewDestinyItem extends Item {
    public NewDestinyItem() {
        this(new Item.Properties());
    }

    public NewDestinyItem(Properties properties) {
        super(properties.stacksTo(16).rarity(Rarity.EPIC));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            CharacterWorldData worldData = CharacterWorldData.get(serverPlayer.server);
            NetworkHandler.sendToPlayer(serverPlayer, new SyncAllCharactersPacket(worldData.save(new CompoundTag()), false));
            NetworkHandler.sendToPlayer(serverPlayer, new OpenRebirthScreenS2CPacket(
                    RebirthMode.NEW_DESTINY, "", 18, "", "", "", ""
            ));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.onemanager.new_destiny").withStyle(ChatFormatting.GRAY));
    }
}
