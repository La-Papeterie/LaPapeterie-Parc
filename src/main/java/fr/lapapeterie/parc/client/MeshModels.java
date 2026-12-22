package fr.lapapeterie.parc.client;

import fr.lapapeterie.parc.Parc;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.*;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Collection;
import java.util.List;
import java.util.function.Function;

/** Modèles de blocs {@code lapapeterie_parc:mesh/<nom>} : le maillage du même nom, avec la texture du même nom. */
final class MeshModels {
    private MeshModels() {}

    static void register() {
        ModelLoadingPlugin.register(plugin -> {
            Mesh.clear();
            plugin.resolveModel().register(ctx -> ctx.id().getNamespace().equals(Parc.MODID) && ctx.id().getPath().startsWith("mesh/")
                    ? new Unbaked(ctx.id().getPath().substring(5)) : null);
        });
    }

    private record Unbaked(String name) implements UnbakedModel {
        @Override public Collection<ResourceLocation> getDependencies() { return List.of(); }
        @Override public void resolveParents(Function<ResourceLocation, UnbakedModel> models) {}
        @Override public BakedModel bake(ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ResourceLocation id) {
            TextureAtlasSprite s = sprites.apply(new Material(TextureAtlas.LOCATION_BLOCKS, Parc.id("block/" + name)));
            return new Baked(Mesh.get(name).bake(s, new org.joml.Matrix4f(state.getRotation().getMatrix())), s);
        }
    }

    private record Baked(List<BakedQuad> quads, TextureAtlasSprite sprite) implements BakedModel {
        @Override public List<BakedQuad> getQuads(BlockState s, Direction side, RandomSource r) { return side == null ? quads : List.of(); }
        @Override public boolean useAmbientOcclusion() { return false; }
        @Override public boolean isGui3d() { return true; }
        @Override public boolean usesBlockLight() { return true; }
        @Override public boolean isCustomRenderer() { return false; }
        @Override public TextureAtlasSprite getParticleIcon() { return sprite; }
        @Override public ItemTransforms getTransforms() { return ItemTransforms.NO_TRANSFORMS; }
        @Override public ItemOverrides getOverrides() { return ItemOverrides.EMPTY; }
    }
}
