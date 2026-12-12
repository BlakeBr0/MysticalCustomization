package com.blakebr0.mysticalcustomization.data;

import com.blakebr0.mysticalagriculture.api.MysticalAgricultureAPI;
import com.blakebr0.mysticalagriculture.api.MysticalAgricultureTags;
import com.blakebr0.mysticalagriculture.api.crop.Crop;
import com.blakebr0.mysticalcustomization.MysticalCustomization;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.InclusiveRange;
import net.neoforged.neoforge.resource.EmptyPackResources;
import org.jspecify.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * A built-in data pack that adds custom crops to the tags Mystical Agriculture gives its own crops, so they behave
 * the same: block mysticalagriculture:crops (and so #minecraft:crops), item mysticalagriculture:seeds (and so #c:seeds)
 * and item mysticalagriculture:essences. Custom crops are only known at runtime, so the tag files are generated.
 */
public final class CropTagsPack extends EmptyPackResources {
    private static final String NAMESPACE = MysticalAgricultureAPI.MOD_ID;
    private static final Identifier CROPS_TAG = tagFile(MysticalAgricultureTags.Blocks.CROPS);
    private static final Identifier SEEDS_TAG = tagFile(MysticalAgricultureTags.Items.SEEDS);
    private static final Identifier ESSENCES_TAG = tagFile(MysticalAgricultureTags.Items.ESSENCES);

    private final Map<Identifier, byte[]> files;

    private CropTagsPack(PackLocationInfo location, PackMetadataSection meta) {
        super(location, meta);
        this.files = createTagFiles();
    }

    public static Pack create() {
        var location = new PackLocationInfo("mod/" + MysticalCustomization.resource("crop_tags"), Component.literal("Mystical Customization Crop Tags"), PackSource.BUILT_IN, Optional.empty());
        var meta = new PackMetadataSection(Component.literal("Tags for custom crops"), new InclusiveRange<>(SharedConstants.getCurrentVersion().packVersion(PackType.SERVER_DATA)));
        var supplier = new Pack.ResourcesSupplier() {
            @Override
            public CropTagsPack openPrimary(PackLocationInfo id) {
                return new CropTagsPack(id, meta);
            }

            @Override
            public CropTagsPack openFull(PackLocationInfo id, Pack.Metadata info) {
                return this.openPrimary(id);
            }
        };

        return Pack.readMetaAndCreate(location, supplier, PackType.SERVER_DATA, new PackSelectionConfig(true, Pack.Position.BOTTOM, false));
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        return type == PackType.SERVER_DATA ? Set.of(NAMESPACE) : Set.of();
    }

    @Nullable
    @Override
    public IoSupplier<InputStream> getResource(PackType type, Identifier location) {
        var bytes = type == PackType.SERVER_DATA ? this.files.get(location) : null;
        return bytes == null ? null : () -> new ByteArrayInputStream(bytes);
    }

    @Override
    public void listResources(PackType type, String namespace, String directory, ResourceOutput output) {
        if (type != PackType.SERVER_DATA)
            return;

        this.files.forEach((location, bytes) -> {
            if (location.getNamespace().equals(namespace) && location.getPath().startsWith(directory + "/")) {
                output.accept(location, () -> new ByteArrayInputStream(bytes));
            }
        });
    }

    private static Map<Identifier, byte[]> createTagFiles() {
        var crops = new JsonArray();
        var seeds = new JsonArray();
        var essences = new JsonArray();

        for (var crop : getCustomCrops()) {
            if (crop.shouldRegisterCropBlock() && crop.getCropBlock() != null)
                crops.add(BuiltInRegistries.BLOCK.getKey(crop.getCropBlock()).toString());
            if (crop.shouldRegisterSeedsItem() && crop.getSeedsItem() != null)
                seeds.add(BuiltInRegistries.ITEM.getKey(crop.getSeedsItem()).toString());
            if (crop.shouldRegisterEssenceItem() && crop.getEssenceItem() != null)
                essences.add(BuiltInRegistries.ITEM.getKey(crop.getEssenceItem()).toString());
        }

        var files = new HashMap<Identifier, byte[]>();

        files.put(CROPS_TAG, tagJson(crops));
        files.put(SEEDS_TAG, tagJson(seeds));
        files.put(ESSENCES_TAG, tagJson(essences));

        return files;
    }

    private static List<Crop> getCustomCrops() {
        return MysticalAgricultureAPI.getCropRegistry().getCrops().stream()
                .filter(crop -> MysticalCustomization.MOD_ID.equals(crop.getId().getNamespace()))
                .toList();
    }

    private static byte[] tagJson(JsonArray values) {
        var json = new JsonObject();

        json.addProperty("replace", false);
        json.add("values", values);

        return json.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static Identifier tagFile(TagKey<?> tag) {
        var location = tag.location();
        return Identifier.fromNamespaceAndPath(location.getNamespace(), Registries.tagsDirPath(tag.registry()) + "/" + location.getPath() + ".json");
    }
}
