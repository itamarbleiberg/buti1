package com.playercharacters.gui;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.playercharacters.CharacterResolver;
import com.playercharacters.character.CharacterLibrary;
import com.playercharacters.character.PlayerCharacter;
import com.playercharacters.config.CharacterSettings;
import com.playercharacters.config.ModelGraphics;
import com.playercharacters.emote.Emote;
import com.playercharacters.emote.EmotePlayer;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.gui.render.state.pip.PictureInPictureRenderState;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/** One pooled PIP texture. Submitting a picture does not extract a player or draw a model on a cache hit. */
public final class EmoteIconRenderer extends PictureInPictureRenderer<EmoteIconRenderer.State> {
	static final long FROZEN = -1;
	private static final Quaternionf ROTATION = new Quaternionf().rotateZ(Mth.PI).rotateX(-8 * Mth.DEG_TO_RAD);
	private final EntityRenderDispatcher entityRenderDispatcher;
	// Fabric can keep this renderer after the wheel closes. Never retain State, Appearance, a player or a model here.
	private @Nullable Object drawnLook;
	private @Nullable String drawnEmote;
	private long drawnSample;
	private static int drawn;

	public EmoteIconRenderer(MultiBufferSource.BufferSource bufferSource, EntityRenderDispatcher entityRenderDispatcher) {
		super(bufferSource);
		this.entityRenderDispatcher = entityRenderDispatcher;
	}

	/** Actual frozen slice draws since startup. The animated center is not a slice. */
	public static int drawnCount() {
		return drawn;
	}

	/** Shared by the current screen's nine pictures; only the reference-free token goes into the renderer cache. */
	static final class Appearance {
		private static final EquipmentSlot[] SLOTS = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST,
			EquipmentSlot.LEGS, EquipmentSlot.FEET};
		private static final PlayerModelPart[] PARTS = PlayerModelPart.values();
		private final Object token = new Object();
		private final LocalPlayer player;
		private final @Nullable PlayerCharacter character;
		private final PlayerSkin skin;
		private final int layers;
		private final HumanoidArm mainArm;
		private final List<PlayerCharacter> library;
		private final EntityModelSet entityModels;
		private final ModelGraphics quality;
		private final int ultraRevision;
		private final ItemStack[] equipment = new ItemStack[SLOTS.length];
		private final float height;

		private Appearance(LocalPlayer player, @Nullable PlayerCharacter character, PlayerSkin skin, int layers, EntityModelSet entityModels,
			ModelGraphics quality, int ultraRevision) {
			this.player = player;
			this.character = character;
			this.skin = skin;
			this.layers = layers;
			this.mainArm = player.getMainArm();
			this.library = CharacterLibrary.all();
			this.entityModels = entityModels;
			this.quality = quality;
			this.ultraRevision = ultraRevision;
			this.height = character != null && character.model() != null ? Math.max(1.8F, character.model().height()) : 1.8F;
			for (int i = 0; i < SLOTS.length; i++) {
				this.equipment[i] = player.getItemBySlot(SLOTS[i]).copy();
			}
		}

		static Appearance resolve(Minecraft client, LocalPlayer player, @Nullable Appearance old) {
			PlayerCharacter character = CharacterResolver.characterFor(player.getUUID());
			// A preview has a closed mouth, even when voice chat is making the in-world skin talk.
			PlayerSkin skin = character != null && character.idleSkin() != null ? character.idleSkin() : player.getSkin();
			int layers = 0;
			for (PlayerModelPart part : PARTS) {
				if (player.isModelPartShown(part)) {
					layers |= part.getMask();
				}
			}
			EntityModelSet models = client.getEntityModels();
			ModelGraphics quality = CharacterSettings.get().modelGraphics();
			// Frozen Ultra pictures drawn with the High fallback get one new token when the near mesh arrives.
			int revision = quality == ModelGraphics.ULTRA && character != null && character.model() != null ? character.model().ultraRevision() : 0;
			// The library publishes a new list/characters on reload; Minecraft replaces its baked models on resource reload.
			if (old != null && old.player == player && old.character == character && old.library == CharacterLibrary.all() && old.entityModels == models
				&& old.quality == quality && old.ultraRevision == revision && old.skin.equals(skin) && old.layers == layers
				&& old.mainArm == player.getMainArm() && old.sameEquipment(player)) {
				return old;
			}
			return new Appearance(player, character, skin, layers, models, quality, revision);
		}

		/** Never catch up skipped frames. The hub remains animated on Low without a model draw at display refresh rate. */
		long previewSample(long elapsedMillis) {
			int step = switch (this.quality) {
				case LOW -> 125; // 8 samples/s
				case MEDIUM -> 80;
				case HIGH -> 50;
				case ULTRA -> 25; // up to 40 samples/s
			};
			return elapsedMillis / step * step;
		}

		private boolean sameEquipment(LocalPlayer player) {
			for (int i = 0; i < SLOTS.length; i++) {
				if (!ItemStack.matches(this.equipment[i], player.getItemBySlot(SLOTS[i]))) {
					return false;
				}
			}
			return true;
		}
	}

	/** A recipe, not an extracted entity. sampleMillis is FROZEN for a slice or the center's animation sample time. */
	public record State(Appearance look, Emote emote, long sampleMillis, ScreenRectangle bounds) implements PictureInPictureRenderState {
		@Override public int x0() { return this.bounds.left(); }
		@Override public int x1() { return this.bounds.right(); }
		@Override public int y0() { return this.bounds.top(); }
		@Override public int y1() { return this.bounds.bottom(); }
		@Override public @Nullable ScreenRectangle scissorArea() { return null; }
		@Override public float scale() { return this.bounds.height() / (this.look.height * 1.12F); }
	}

	@Override
	public Class<State> getRenderStateClass() {
		return State.class;
	}

	@Override
	protected boolean textureIsReadyToBlit(State state) {
		return this.drawnLook == state.look.token && state.emote.id().equals(this.drawnEmote) && this.drawnSample == state.sampleMillis;
	}

	@Override
	protected void renderToTexture(State state, PoseStack poseStack) {
		// Vanilla calls this on either a content miss or a physical texture-size miss, never for a cached blit.
		Appearance look = state.look;
		boolean frozen = state.sampleMillis == FROZEN;
		long elapsed = frozen ? Math.round(state.emote.iconTime() * 1000.0F) : state.sampleMillis;
		boolean fourLegs = look.character != null && look.character.model() != null && look.character.model().extras().fourLegs();
		poseStack.translate(0.0F, look.height / 2.0F + (fourLegs ? 0.05F : 0.0F), 0.0F);
		poseStack.mulPose(ROTATION);
		Minecraft client = Minecraft.getInstance();
		client.gameRenderer.getLighting().setupFor(Lighting.Entry.ENTITY_IN_UI);
		FeatureRenderDispatcher features = client.gameRenderer.getFeatureRenderDispatcher();
		UUID id = look.player.getUUID();
		CharacterResolver.withPreview(id, look.character, 0.0F, () -> EmotePlayer.withPreviewSample(id, state.emote, elapsed, look.quality, () -> {
			AvatarRenderState avatar = this.entityRenderDispatcher.getPlayerRenderer(look.player).createRenderState(look.player, 1.0F);
			// Ultra opts both portraits into its near mesh. Keep the cheaper moving hub on the other tiers.
			avatar.distanceToCameraSq = look.quality == ModelGraphics.ULTRA ? 5.0 * 5.0 : frozen ? 20.0 * 20.0 : 32.0 * 32.0;
			avatar.lightCoords = LightTexture.FULL_BRIGHT;
			avatar.shadowPieces.clear();
			avatar.outlineColor = 0;
			avatar.nameTag = null;
			avatar.scoreText = null;
			avatar.displayFireAnimation = false;
			avatar.hasRedOverlay = false;
			avatar.bodyRot = 205.0F;
			avatar.yRot = avatar.xRot = 0.0F;
			avatar.boundingBoxWidth /= avatar.scale;
			avatar.boundingBoxHeight /= avatar.scale;
			avatar.scale = 1.0F;
			this.entityRenderDispatcher.submit(avatar, new CameraRenderState(), 0.0, 0.0, 0.0, poseStack, features.getSubmitNodeStorage());
		}));
		features.renderAllFeatures();
		this.drawnLook = look.token;
		this.drawnEmote = state.emote.id();
		this.drawnSample = state.sampleMillis;
		if (frozen) {
			drawn++;
		}
	}

	@Override
	protected float getTranslateY(int height, int guiScale) {
		return height / 2.0F;
	}

	@Override
	protected String getTextureLabel() {
		return "emote portrait";
	}
}
