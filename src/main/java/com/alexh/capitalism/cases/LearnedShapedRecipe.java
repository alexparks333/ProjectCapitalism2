package com.alexh.capitalism.cases;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.neoforged.neoforge.common.CommonHooks;

// A shaped crafting recipe only players who LEARNED it can make ("type": "capitalism:learned_shaped", "learn": a
// CrateRecipes.Learnable id): they get "result"; anyone else (and a Crafter block) gets nothing. Creative always can.
// The crafting player is known thanks to mixin/CraftingMenuMixin (as for occupation/JobShapedRecipe).
public class LearnedShapedRecipe extends ShapedRecipe {

    public static final MapCodec<LearnedShapedRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(
        i -> i.group(
                Recipe.CommonInfo.MAP_CODEC.forGetter(o -> o.commonInfo),
                CraftingRecipe.CraftingBookInfo.MAP_CODEC.forGetter(o -> o.bookInfo),
                ShapedRecipePattern.MAP_CODEC.forGetter(o -> o.pattern),
                ItemStackTemplate.CODEC.fieldOf("result").forGetter(o -> o.learnedResult),
                Codec.STRING.fieldOf("learn").forGetter(o -> o.learn)
            )
            .apply(i, LearnedShapedRecipe::new)
    );
    public static final StreamCodec<RegistryFriendlyByteBuf, LearnedShapedRecipe> STREAM_CODEC = StreamCodec.composite(
        Recipe.CommonInfo.STREAM_CODEC, o -> o.commonInfo,
        CraftingRecipe.CraftingBookInfo.STREAM_CODEC, o -> o.bookInfo,
        ShapedRecipePattern.STREAM_CODEC, o -> o.pattern,
        ItemStackTemplate.STREAM_CODEC, o -> o.learnedResult,
        ByteBufCodecs.STRING_UTF8, o -> o.learn,
        LearnedShapedRecipe::new
    );
    public static final RecipeSerializer<LearnedShapedRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    private final ItemStackTemplate learnedResult;
    private final String learn;

    public LearnedShapedRecipe(Recipe.CommonInfo commonInfo, CraftingRecipe.CraftingBookInfo bookInfo, ShapedRecipePattern pattern,
                               ItemStackTemplate result, String learn) {
        super(commonInfo, bookInfo, pattern, result);
        this.learnedResult = result;
        this.learn = learn;
    }

    public String learn() {
        return this.learn;
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public RecipeSerializer<ShapedRecipe> getSerializer() {
        return (RecipeSerializer) SERIALIZER;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        Player crafter = CommonHooks.getCraftingPlayer();
        if (crafter != null && (crafter.isCreative() || CrateRecipes.knows(crafter, this.learn))) return super.assemble(input);
        return ItemStack.EMPTY;
    }
}
