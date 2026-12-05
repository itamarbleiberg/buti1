package com.playercharacters.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.playercharacters.PlayerCharactersClient;
import com.playercharacters.emote.Emote;
import com.playercharacters.emote.EmoteMusic;
import com.playercharacters.emote.EmotePlayer;
import com.playercharacters.emote.Emotes;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** Eight frozen emotes per page, with a looping preview of the selection in the hub. */
public final class EmoteWheelScreen extends Screen {
	public static final int PER_PAGE = 8;
	private static final Identifier SLICE = texture("wheel_slice");
	private static final Identifier SELECTED_SLICE = texture("wheel_slice_hover");
	private static final Identifier HUB = texture("wheel_hub");
	private static final Identifier VIGNETTE = texture("wheel_vignette");
	private static final Identifier ARROW = texture("wheel_arrow");
	private static final Component HINT = Component.translatable("playercharacters.emote_wheel.hint");
	// Wheel units, matching tools/EmoteWheelTextures.java. The outer radius is 1; the hub disc fills 0.86 of its sprite.
	private static final float SLICE_HALF_WIDTH = 0.4727F, SLICE_TOP = -1.09F, SLICE_BOTTOM = -0.3165F, INNER = 0.44F;
	private static final int PANEL = 0xF014202C, TEXT = 0xFFF5F8FA, MUTED = 0xFFD2DEE5, ACCENT = 0xFF92ECDE;
	private static final long HOLD_MILLIS = 300;
	private static int lastPage;
	private static int lastSlot;

	private final KeyMapping key;
	private final long openedAt = Util.getMillis();
	private final List<Emote> emotes = Emotes.all();
	private boolean keyHeld;
	private boolean changedSinceOpen;
	private int page = lastPage;
	private int slot = lastSlot;
	private long chosenAt = this.openedAt;
	private long pageChangedAt = -300;
	private int radius, centerY;
	private ScreenRectangle centerBounds = ScreenRectangle.empty();
	private List<FormattedCharSequence> hintLines = List.of();
	private Component pageLabel = Component.empty(), header = Component.empty(), selectedName = Component.empty();
	private EmoteIconRenderer.@Nullable Appearance appearance;
	private List<EmoteIconRenderer.State> slices = List.of();
	private int iconsSubmitted;

	public EmoteWheelScreen(KeyMapping key) {
		super(Component.translatable("playercharacters.emote_wheel"));
		this.key = key;
		// Opening a screen releases all key bindings, so ask the keyboard whether the key is still held down.
		InputConstants.Key bound = KeyBindingHelper.getBoundKeyOf(key);
		this.keyHeld = bound.getType() == InputConstants.Type.KEYSYM && InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), bound.getValue());
		EmoteMusic.rescan();
	}

	private static Identifier texture(String name) {
		return Identifier.fromNamespaceAndPath(PlayerCharactersClient.MOD_ID, "textures/gui/" + name + ".png");
	}

	private int pages() {
		return (this.emotes.size() + PER_PAGE - 1) / PER_PAGE;
	}

	private @Nullable Emote emoteAt(int page, int slot) {
		int index = page * PER_PAGE + slot;
		return index < this.emotes.size() ? this.emotes.get(index) : null;
	}

	public Emote selected() {
		Emote emote = this.emoteAt(this.page, this.slot);
		return emote != null ? emote : this.emotes.getFirst();
	}

	/** Number of slice pictures actually submitted last frame, including cached blits. */
	public int iconsShown() {
		return this.iconsSubmitted;
	}

	@Override
	protected void init() {
		this.hintLines = this.font.split(HINT, Math.max(1, this.width - 24));
		int topRoom = 26;
		int hudRoom = Mth.clamp((this.height - 156) / 2, 4, 38); // at normal sizes, clear both the hotbar and the health row
		int bottomRoom = 30 + this.hintLines.size() * this.font.lineHeight + hudRoom;
		int wheelHeight = Math.max(2, this.height - topRoom - bottomRoom);
		this.radius = Math.max(1, Math.min(170, Math.min((this.width - 64) / 2, wheelHeight / 2)));
		this.centerY = topRoom + wheelHeight / 2;
		this.centerBounds = square(this.width / 2, this.centerY, Math.round(this.radius * 0.74F));
		this.slices = List.of(); // resize: rebuild placements, not appearances
		this.updateLabels();
	}

	private void updateLabels() {
		this.pageLabel = Component.translatable("playercharacters.emote_wheel.page", this.page + 1, this.pages());
		this.header = Component.empty().append(this.title.copy().withStyle(ChatFormatting.BOLD)).append("   ").append(this.pageLabel);
		Emote chosen = this.selected();
		var name = Component.translatable(chosen.translationKey()).withStyle(ChatFormatting.BOLD);
		if (chosen.music() != null || EmoteMusic.fileFor(chosen) != null) {
			name.append(Component.literal("  \u266b").withStyle(ChatFormatting.AQUA));
		}
		this.selectedName = name;
	}

	@Override
	protected void updateNarrationState(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, this.title, this.pageLabel);
		output.add(NarratedElementType.POSITION, Component.translatable("narrator.select", Component.translatable(this.selected().translationKey())),
			Component.translatable("narrator.position.list", this.slot + 1, Math.min(PER_PAGE, this.emotes.size() - this.page * PER_PAGE)));
		output.add(NarratedElementType.USAGE, HINT);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		blit(graphics, VIGNETTE, 0, 0, this.width, this.height, -1);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		long now = Util.getMillis();
		int cx = this.width / 2;
		this.drawWheel(graphics, cx);
		graphics.nextStratum();
		this.drawPictures(graphics, cx, now);
		graphics.nextStratum();
		this.drawLabels(graphics, cx, now);
		for (int side = -1; side <= 1; side += 2) {
			int ax = this.arrowX(side);
			boolean hot = this.overArrow(mouseX, mouseY, side);
			graphics.fill(ax - 11, this.centerY - 12, ax + 12, this.centerY + 13, hot ? 0xFF365459 : PANEL);
			graphics.pose().pushMatrix();
			graphics.pose().translate(ax, this.centerY);
			if (side < 0) {
				graphics.pose().rotate(Mth.PI); // mirroring X reverses the quad's winding and culls the left arrow
			}
			blit(graphics, ARROW, -8, -8, 16, 16, hot ? -1 : MUTED);
			graphics.pose().popMatrix();
		}
	}

	private void drawWheel(GuiGraphics graphics, int cx) {
		int r = this.radius;
		int x = Math.round(-SLICE_HALF_WIDTH * r), y = Math.round(SLICE_TOP * r);
		int w = Math.round(2 * SLICE_HALF_WIDTH * r), h = Math.round((SLICE_BOTTOM - SLICE_TOP) * r);
		for (int i = 0; i < PER_PAGE; i++) {
			graphics.pose().pushMatrix();
			graphics.pose().translate(cx, this.centerY);
			graphics.pose().rotate(i * Mth.PI / 4.0F);
			blit(graphics, i == this.slot ? SELECTED_SLICE : SLICE, x, y, w, h, this.emoteAt(this.page, i) == null ? 0x59FFFFFF : -1);
			graphics.pose().popMatrix();
		}
		int hub = Math.round(r * (INNER - 0.035F) / 0.86F);
		blit(graphics, HUB, cx - hub, this.centerY - hub, hub * 2, hub * 2, -1);
	}

	private static void blit(GuiGraphics graphics, Identifier texture, int x, int y, int w, int h, int tint) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0, w, h, w, h, tint);
	}

	private static ScreenRectangle square(int cx, int cy, int side) {
		side = Math.max(1, side);
		return new ScreenRectangle(cx - side / 2, cy - side / 2, side, side);
	}

	private void drawPictures(GuiGraphics graphics, int cx, long now) {
		this.iconsSubmitted = 0;
		LocalPlayer player = this.minecraft.player;
		if (player == null) {
			this.releasePictures();
			return;
		}
		EmoteIconRenderer.Appearance look = EmoteIconRenderer.Appearance.resolve(this.minecraft, player, this.appearance);
		if (this.appearance != look || this.slices.isEmpty()) {
			this.appearance = look;
			List<EmoteIconRenderer.State> pictures = new ArrayList<>(PER_PAGE);
			int side = Math.round(this.radius * (1.0F - INNER) * 0.89F);
			float middle = this.radius * (1.0F + INNER) / 2.0F;
			for (int i = 0; i < PER_PAGE; i++) {
				Emote emote = this.emoteAt(this.page, i);
				if (emote != null) {
					double angle = Math.toRadians(i * 45 - 90);
					int x = cx + Math.round((float) Math.cos(angle) * middle);
					int y = this.centerY + Math.round((float) Math.sin(angle) * middle);
					pictures.add(new EmoteIconRenderer.State(look, emote, EmoteIconRenderer.FROZEN, square(x, y, side)));
				}
			}
			this.slices = pictures;
		}
		// Fabric leases renderers by traversal order. Submit the same recipes and bounds even on a cache hit.
		for (EmoteIconRenderer.State picture : this.slices) {
			graphics.guiRenderState.submitPicturesInPictureState(picture);
			this.iconsSubmitted++;
		}
		graphics.nextStratum(); // center always comes after every slice, regardless of intersecting bounds
		long sample = look.previewSample(now - this.chosenAt);
		graphics.guiRenderState.submitPicturesInPictureState(new EmoteIconRenderer.State(look, this.selected(), sample, this.centerBounds));
	}

	private void releasePictures() {
		this.slices = List.of();
		this.appearance = null;
	}

	@Override
	public void removed() {
		this.releasePictures();
		super.removed();
	}

	private void drawLabels(GuiGraphics graphics, int cx, long now) {
		int top = this.centerY - this.radius - 23;
		float headerScale = this.fitScale(this.header, this.width - 18, 1.0F);
		int half = Math.max(30, Math.round(this.font.width(this.header) * headerScale / 2) + 7);
		graphics.fill(cx - half, top, cx + half, top + 18, PANEL);
		this.drawScaled(graphics, this.header, cx, top + 7, headerScale);
		// The active segment is taller as well as brighter. Page turns change this even when the slot stays put.
		int count = this.pages(), left = cx - half + 5, track = (half - 5) * 2;
		for (int p = 0; p < count; p++) {
			boolean active = p == this.page;
			int color = !active ? 0xFF71818E : now - this.pageChangedAt < 300 ? TEXT : ACCENT;
			graphics.fill(left + p * track / count, top + (active ? 13 : 15), left + (p + 1) * track / count - 2, top + 16, color);
		}

		// Keep the selected name on its own high-contrast plate, not on the world or hotbar. The keycap identifies the slot.
		int y = this.centerY + this.radius + 4;
		float scale = this.fitScale(this.selectedName, this.width - 44, this.radius >= 54 ? 1.5F : 1.0F);
		int nameWidth = Math.round(this.font.width(this.selectedName) * scale);
		left = cx - (nameWidth + 30) / 2;
		graphics.fill(left, y, left + nameWidth + 30, y + 20, PANEL);
		graphics.fill(left + 4, y + 4, left + 16, y + 16, ACCENT);
		graphics.drawString(this.font, Integer.toString(this.slot + 1), left + 7, y + 6, 0xFF11252B, false);
		this.drawScaled(graphics, this.selectedName, left + 22 + nameWidth / 2, y + 10, scale);
		y += 23;
		for (FormattedCharSequence line : this.hintLines) {
			half = this.font.width(line) / 2 + 4;
			graphics.fill(cx - half, y - 1, cx + half, y + this.font.lineHeight, PANEL);
			graphics.drawCenteredString(this.font, line, cx, y, MUTED);
			y += this.font.lineHeight;
		}
	}

	private float fitScale(Component label, int available, float preferred) {
		return Math.min(preferred, Math.max(1, available) / (float) Math.max(1, this.font.width(label)));
	}

	private void drawScaled(GuiGraphics graphics, Component text, int cx, int cy, float scale) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(cx, Math.round(cy - this.font.lineHeight * scale / 2));
		graphics.pose().scale(scale, scale);
		graphics.drawCenteredString(this.font, text, 0, 0, TEXT);
		graphics.pose().popMatrix();
	}

	private int arrowX(int side) {
		return this.width / 2 + side * Math.min(this.width / 2 - 12, this.radius + 34);
	}

	private boolean overArrow(double x, double y, int side) {
		return Math.abs(x - this.arrowX(side)) <= 12 && Math.abs(y - this.centerY) <= 14;
	}

	@Override
	public void mouseMoved(double mouseX, double mouseY) {
		double dx = mouseX - this.width / 2, dy = mouseY - this.centerY;
		double deadZone = this.radius * INNER * 0.9;
		if (this.overArrow(mouseX, mouseY, -1) || this.overArrow(mouseX, mouseY, 1) || Math.abs(dx) > this.radius + 22 || dx * dx + dy * dy < deadZone * deadZone) {
			return; // keep the current choice over the middle or the page arrows
		}
		int pointed = Math.floorMod((int) Math.round((Math.toDegrees(Math.atan2(dy, dx)) + 90) / 45.0), PER_PAGE);
		if (this.emoteAt(this.page, pointed) != null) {
			this.choose(this.page, pointed);
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (scrollY != 0) {
			this.step(scrollY > 0 ? -1 : 1);
		}
		return true;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
			this.onClose();
			return true;
		}
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
			return false;
		}
		for (int side = -1; side <= 1; side += 2) {
			if (this.overArrow(event.x(), event.y(), side)) {
				this.turnPage(side);
				return true;
			}
		}
		this.play();
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (this.key.matches(event)) {
			if (!this.keyHeld) {
				this.onClose(); // pressed again: close
			}
			return true;
		}
		switch (event.key()) {
			case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER, InputConstants.KEY_SPACE -> {
				this.play();
				return true;
			}
			case InputConstants.KEY_LEFT -> {
				this.turnPage(-1);
				return true;
			}
			case InputConstants.KEY_RIGHT -> {
				this.turnPage(1);
				return true;
			}
			case InputConstants.KEY_UP -> {
				this.step(-1);
				return true;
			}
			case InputConstants.KEY_DOWN -> {
				this.step(1);
				return true;
			}
			default -> {
			}
		}
		int digit = event.key() - InputConstants.KEY_1;
		if (digit >= 0 && digit < PER_PAGE && this.emoteAt(this.page, digit) != null) {
			this.choose(this.page, digit);
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		if (this.key.matches(event) && this.keyHeld) {
			this.keyHeld = false;
			if (Util.getMillis() - this.openedAt >= HOLD_MILLIS) {
				if (this.changedSinceOpen) {
					this.play();
				} else {
					this.onClose();
				}
			}
			return true;
		}
		return super.keyReleased(event);
	}

	/** Moves the highlight by {@code delta} emotes, across pages. */
	public void step(int delta) {
		int index = Math.floorMod(this.page * PER_PAGE + this.slot + delta, this.emotes.size());
		this.choose(index / PER_PAGE, index % PER_PAGE);
	}

	public void turnPage(int delta) {
		int page = Math.floorMod(this.page + delta, this.pages());
		int slot = Math.min(this.slot, Math.max(0, this.emotes.size() - page * PER_PAGE - 1));
		this.choose(page, slot);
	}

	private void choose(int page, int slot) {
		if (page == this.page && slot == this.slot) {
			return;
		}
		this.changedSinceOpen = true;
		this.chosenAt = Util.getMillis();
		if (page != this.page) {
			this.pageChangedAt = this.chosenAt;
			this.slices = List.of();
		}
		this.page = page;
		this.slot = slot;
		this.updateLabels();
	}

	/** Plays the highlighted emote and closes the wheel. */
	public void play() {
		Emote emote = this.selected();
		this.onClose();
		EmotePlayer.playLocal(emote);
	}

	@Override
	public void onClose() {
		lastPage = this.page;
		lastSlot = Mth.clamp(this.slot, 0, PER_PAGE - 1);
		super.onClose();
	}
}
