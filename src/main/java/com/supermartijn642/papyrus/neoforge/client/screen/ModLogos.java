package com.supermartijn642.papyrus.neoforge.client.screen;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.screen.ModLogo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.util.Util;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.resource.ResourcePackLoader;
import net.neoforged.neoforgespi.language.IModInfo;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Loads the logos of mods in the background, scaled down to about the size they're drawn at, and keeps them for the rest
 * of the game.
 */
final class ModLogos {

    /**
     * Logos are drawn at up to 22 pixels, which is 88 on a screen with gui scale 4.
     */
    private static final int MAX_SIZE = 96;

    /**
     * Holds an empty optional while a logo loads and for mods without one. Only used on the render thread.
     */
    private static final Map<String,Optional<ModLogo>> LOGOS = new HashMap<>();

    private ModLogos(){
    }

    static ModLogo get(String modid){
        Optional<ModLogo> logo = LOGOS.get(modid);
        if(logo == null){
            LOGOS.put(modid, Optional.empty());
            Util.backgroundExecutor().execute(() -> load(modid));
            return null;
        }
        return logo.orElse(null);
    }

    private static void load(String modid){
        try{
            String file = ModList.get().getModContainerById(modid).flatMap(container -> iconFile(container.getModInfo())).orElse(null);
            Pack.ResourcesSupplier supplier = ResourcePackLoader.getPackFor(modid).orElse(null);
            if(file == null || file.isEmpty() || supplier == null)
                return;
            NativeImage image;
            PackLocationInfo location = new PackLocationInfo("mod/" + modid, Component.empty(), PackSource.BUILT_IN, Optional.empty());
            try(PackMetadataResources resources = supplier.openMetadata(location)){
                IoSupplier<InputStream> resource = resources.getRootResource(file.split("[/\\\\]"));
                if(resource == null)
                    return;
                try(InputStream stream = resource.get()){
                    image = NativeImage.read(stream);
                }
            }
            boolean smooth = Math.max(image.getWidth(), image.getHeight()) > MAX_SIZE;
            NativeImage scaled = smooth ? shrink(image) : image;
            Minecraft.getInstance().execute(() -> register(modid, scaled, smooth));
        }catch(Exception e){
            PapyrusCore.LOGGER.warn("Failed to load the logo of mod '" + modid + "'!", e);
        }
    }

    /**
     * From 26.2 a mod names its square icon {@code iconFile}. Mods which only have a {@code logoFile} keep that one.
     */
    private static Optional<String> iconFile(IModInfo mod){
        return mod.getConfig().<String>getConfigElement("iconFile")
            .or(() -> mod.getOwningFile().getConfig().getConfigElement("iconFile"))
            .or(mod::getLogoFile);
    }

    private static void register(String modid, NativeImage image, boolean smooth){
        Identifier id = Identifier.fromNamespaceAndPath(Papyrus.MODID, "mod_logo/" + modid);
        ModLogo logo = new ModLogo(id, image.getWidth(), image.getHeight());
        FilterMode filter = smooth ? FilterMode.LINEAR : FilterMode.NEAREST;
        GpuSampler sampler = RenderSystem.getSamplerCache().getSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, filter, filter, false);
        try(image){
            TextureResources texture = TextureResources.from2dImage(id::toString, image, sampler);
            Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(texture));
        }
        LOGOS.put(modid, Optional.of(logo));
    }

    /**
     * Averages blocks of pixels so the image fits in the maximum size. Closes the given image.
     */
    private static NativeImage shrink(NativeImage image){
        try(image){
            int width = image.getWidth(), height = image.getHeight();
            float scale = (float)MAX_SIZE / Math.max(width, height);
            int newWidth = Math.max(1, Math.round(width * scale)), newHeight = Math.max(1, Math.round(height * scale));
            NativeImage result = new NativeImage(newWidth, newHeight, false);
            for(int y = 0; y < newHeight; y++){
                for(int x = 0; x < newWidth; x++){
                    int fromX = x * width / newWidth, toX = Math.max(fromX + 1, (x + 1) * width / newWidth);
                    int fromY = y * height / newHeight, toY = Math.max(fromY + 1, (y + 1) * height / newHeight);
                    result.setPixel(x, y, average(image, fromX, fromY, toX, toY));
                }
            }
            return result;
        }
    }

    private static int average(NativeImage image, int fromX, int fromY, int toX, int toY){
        // Colours are weighted by their alpha, so transparent pixels don't darken the edges
        long alpha = 0, red = 0, green = 0, blue = 0;
        for(int y = fromY; y < toY; y++){
            for(int x = fromX; x < toX; x++){
                int pixel = image.getPixel(x, y);
                int pixelAlpha = pixel >>> 24;
                alpha += pixelAlpha;
                red += (long)(pixel >> 16 & 0xFF) * pixelAlpha;
                green += (long)(pixel >> 8 & 0xFF) * pixelAlpha;
                blue += (long)(pixel & 0xFF) * pixelAlpha;
            }
        }
        if(alpha == 0)
            return 0;
        int count = (toX - fromX) * (toY - fromY);
        return (int)(alpha / count) << 24 | (int)(red / alpha) << 16 | (int)(green / alpha) << 8 | (int)(blue / alpha);
    }
}
