package com.onemanager.faction;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Pure NBT-serializable representation of a faction's Minecraft banner (base color + pattern layers).
 */
public class FactionBannerData {
    public static final String KEY_HAS_BANNER = "has_banner";
    public static final String KEY_BASE_COLOR = "base_color";
    public static final String KEY_LAYERS = "layers";
    public static final String KEY_PATTERN = "pattern";
    public static final String KEY_COLOR = "color";

    public record BannerLayerEntry(String patternKey, int dyeColorId) {
        public BannerLayerEntry {
            patternKey = patternKey != null ? patternKey : "";
            dyeColorId = Math.max(0, Math.min(15, dyeColorId));
        }

        public CompoundTag toNBT() {
            CompoundTag tag = new CompoundTag();
            tag.putString(KEY_PATTERN, patternKey);
            tag.putInt(KEY_COLOR, dyeColorId);
            return tag;
        }

        public static BannerLayerEntry fromNBT(CompoundTag tag) {
            if (tag == null) {
                return new BannerLayerEntry("", 0);
            }
            return new BannerLayerEntry(tag.getString(KEY_PATTERN), tag.getInt(KEY_COLOR));
        }
    }

    public static final StreamCodec<ByteBuf, FactionBannerData> STREAM_CODEC = StreamCodec.of(
            (buf, banner) -> {
                ByteBufCodecs.BOOL.encode(buf, banner.hasBanner());
                ByteBufCodecs.VAR_INT.encode(buf, banner.getBaseColorId());
                List<BannerLayerEntry> layers = banner.getLayers();
                ByteBufCodecs.VAR_INT.encode(buf, layers.size());
                for (BannerLayerEntry layer : layers) {
                    ByteBufCodecs.STRING_UTF8.encode(buf, layer.patternKey());
                    ByteBufCodecs.VAR_INT.encode(buf, layer.dyeColorId());
                }
            },
            buf -> {
                boolean has = ByteBufCodecs.BOOL.decode(buf);
                int baseColor = ByteBufCodecs.VAR_INT.decode(buf);
                int count = Math.max(0, Math.min(64, ByteBufCodecs.VAR_INT.decode(buf)));
                List<BannerLayerEntry> layers = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    String pattern = ByteBufCodecs.STRING_UTF8.decode(buf);
                    int color = ByteBufCodecs.VAR_INT.decode(buf);
                    layers.add(new BannerLayerEntry(pattern, color));
                }
                return new FactionBannerData(has, baseColor, layers);
            }
    );

    private final boolean hasBanner;
    private final int baseColorId;
    private final List<BannerLayerEntry> layers;

    public FactionBannerData(boolean hasBanner, int baseColorId, List<BannerLayerEntry> layers) {
        this.hasBanner = hasBanner;
        this.baseColorId = Math.max(0, Math.min(15, baseColorId));
        this.layers = layers != null ? List.copyOf(layers) : Collections.emptyList();
    }

    public static FactionBannerData empty() {
        return new FactionBannerData(false, DyeColor.WHITE.getId(), Collections.emptyList());
    }

    public static FactionBannerData fromItemStack(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof BannerItem bannerItem)) {
            return empty();
        }
        int baseColor = bannerItem.getColor().getId();
        BannerPatternLayers patternLayers = stack.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
        List<BannerLayerEntry> entries = new ArrayList<>();
        if (patternLayers != null) {
            for (BannerPatternLayers.Layer layer : patternLayers.layers()) {
                String key = layer.pattern().unwrapKey()
                        .map(k -> k.location().toString())
                        .orElse("");
                if (!key.isEmpty()) {
                    entries.add(new BannerLayerEntry(key, layer.color().getId()));
                }
            }
        }
        return new FactionBannerData(true, baseColor, entries);
    }

    public boolean hasBanner() {
        return hasBanner;
    }

    public int getBaseColorId() {
        return baseColorId;
    }

    public List<BannerLayerEntry> getLayers() {
        return layers;
    }

    public CompoundTag toNBT() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(KEY_HAS_BANNER, hasBanner);
        tag.putInt(KEY_BASE_COLOR, baseColorId);
        ListTag list = new ListTag();
        for (BannerLayerEntry entry : layers) {
            list.add(entry.toNBT());
        }
        tag.put(KEY_LAYERS, list);
        return tag;
    }

    public static FactionBannerData fromNBT(CompoundTag tag) {
        if (tag == null || tag.isEmpty() || !tag.getBoolean(KEY_HAS_BANNER)) {
            return empty();
        }
        int baseColor = tag.getInt(KEY_BASE_COLOR);
        List<BannerLayerEntry> list = new ArrayList<>();
        if (tag.contains(KEY_LAYERS, Tag.TAG_LIST)) {
            ListTag raw = tag.getList(KEY_LAYERS, Tag.TAG_COMPOUND);
            for (int i = 0; i < raw.size(); i++) {
                BannerLayerEntry entry = BannerLayerEntry.fromNBT(raw.getCompound(i));
                if (!entry.patternKey().isEmpty()) {
                    list.add(entry);
                }
            }
        }
        return new FactionBannerData(true, baseColor, list);
    }

    public FactionBannerData copy() {
        return new FactionBannerData(hasBanner, baseColorId, layers);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FactionBannerData that)) return false;
        return hasBanner == that.hasBanner && baseColorId == that.baseColorId && Objects.equals(layers, that.layers);
    }

    @Override
    public int hashCode() {
        return Objects.hash(hasBanner, baseColorId, layers);
    }
}
