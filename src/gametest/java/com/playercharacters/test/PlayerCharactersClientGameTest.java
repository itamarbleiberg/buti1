package com.playercharacters.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.playercharacters.CharacterResolver;
import com.playercharacters.character.CharacterLibrary;
import com.playercharacters.character.CharacterModel;
import com.playercharacters.character.CharacterModel.UltraStatus;
import com.playercharacters.character.PlayerCharacter;
import com.playercharacters.config.CharacterSettings;
import com.playercharacters.config.Choice;
import com.playercharacters.config.ModelGraphics;
import com.playercharacters.effects.CharacterParticles;
import com.playercharacters.effects.CigaretteSmoke;
import com.playercharacters.emote.Emote;
import com.playercharacters.emote.EmoteChat;
import com.playercharacters.emote.EmotePlayer;
import com.playercharacters.emote.EmotePose;
import com.playercharacters.emote.Emotes;
import com.playercharacters.gui.EmoteIconRenderer;
import com.playercharacters.gui.EmoteWheelScreen;
import com.playercharacters.effects.FartEffects;
import com.playercharacters.effects.FartScreen;
import com.playercharacters.effects.MiddleFingerEmote;
import com.playercharacters.gui.CharacterMenuScreen;
import com.playercharacters.gui.CharacterPickerScreen;
import com.playercharacters.render.CharacterModelRenderer;
import com.playercharacters.render.CharacterRenderState;
import com.playercharacters.render.FirstPersonHands;
import com.playercharacters.voice.TalkTracker;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/**
 * Starts the real game, makes a world, and checks the mod end to end: the eleven 3D example characters and a skin
 * character on another player (armor hidden, held item and name tag kept), talking jaws and mouths (through Simple
 * Voice Chat when it is installed), farts and the middle finger, emotes (also while walking), the emote wheel and its
 * pictures, local character choices, your own emote music, the four-legged wolf and the queen's rifle, graphics tiers,
 * the key binds and the menus. Screenshots end up in the game directory's screenshots folder.
 * <p>
 * Optional system properties: {@code playercharacters.test.v2jar} to {@code playercharacters.test.v9jar}, older jars
 * of the mod, to check that characters folders made by them are brought up to date.
 */
@SuppressWarnings("UnstableApiUsage")
public class PlayerCharactersClientGameTest implements FabricClientGameTest {
	private static final UUID FRIEND = UUID.fromString("5f1a6c3e-1111-4222-8333-00000000f00d");
	private static final List<String> MODELS = List.of("Alien", "Robot", "Frog", "Burger", "Penguin", "SpongeBob", "Skinny Alien", "Blue", "White Queen",
		"Black Wolf", "Skibidi Toilet");
	private static final List<String> MODEL_FILES = List.of("model.obj", "character.json", "icon.png");
	private static final String V8_MARKER = "Alien\nRobot 3D\nFrog 3D\nBurger\nPenguin\nSpongeBob\nSkinny Alien\nBlue\nWhite Queen\nBlack Wolf\n";

	@Override
	public void runTest(ClientGameTestContext context) {
		// Start from default settings, even if an earlier test run saved some.
		context.runOnClient(client -> {
			CharacterSettings settings = CharacterSettings.get();
			settings.setTalkingMouths(true);
			settings.setFartDetection(true);
			settings.setMiddleFinger(true);
			settings.setDefaultChoice(Choice.OWN_SKIN);
			settings.setChoice(FRIEND, "Friend", Choice.DEFAULT);
			settings.setChoice(client.getUser().getProfileId(), client.getUser().getName(), Choice.DEFAULT);
		});
		if (FabricLoader.getInstance().isModLoaded("voicechat")) {
			context.runOnClient(client -> VoiceChatCheck.finishOnboarding());
		}

		String quick = System.getProperty("playercharacters.test.quick");
		if (quick != null) {
			switch (quick) {
				case "bench" -> benchmark(context);
				case "emotes" -> emoteSheet(context);
				default -> quickLook(context);
			}
			return;
		}
		checkExamples(context);
		String v2jar = System.getProperty("playercharacters.test.v2jar");
		if (v2jar != null) {
			checkUpgradeFromVersion2(context, Path.of(v2jar));
		}
		String v3jar = System.getProperty("playercharacters.test.v3jar");
		if (v3jar != null) {
			checkUpgradeFromVersion3(context, Path.of(v3jar));
		}
		String v4jar = System.getProperty("playercharacters.test.v4jar");
		if (v4jar != null) {
			checkUpgradeFromVersion4(context, Path.of(v4jar));
		}
		String v5jar = System.getProperty("playercharacters.test.v5jar");
		if (v5jar != null) {
			checkUpgradeFromVersion5(context, Path.of(v5jar));
		}
		String v6jar = System.getProperty("playercharacters.test.v6jar");
		if (v6jar != null) {
			checkUpgradeFromOlder(context, Path.of(v6jar), 6);
		}
		String v7jar = System.getProperty("playercharacters.test.v7jar");
		if (v7jar != null) {
			checkUpgradeFromOlder(context, Path.of(v7jar), 7);
		}
		String v8jar = System.getProperty("playercharacters.test.v8jar");
		if (v8jar != null) {
			checkUpgradeFromOlder(context, Path.of(v8jar), 8);
		}
		String v9jar = System.getProperty("playercharacters.test.v9jar");
		if (v9jar != null) {
			checkUpgradeFromOlder(context, Path.of(v9jar), 9);
		}
		addSkinCharacter(context);

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("time set noon");
			world.getServer().runCommand("weather clear");
			world.getClientWorld().waitForChunksRender();
			context.runOnClient(client -> client.options.fov().set(40));

			// Another player in diamond armor holding a sword, standing in front of us.
			context.runOnClient(PlayerCharactersClientGameTest::spawnFriend);
			context.waitTicks(10);
			check(context.computeOnClient(client -> CharacterResolver.characterFor(FRIEND)) == null, "friend keeps own skin by default");
			context.takeScreenshot("01-friend-normal-with-armor");

			// A skin character: armor hidden, sword still there.
			setChoice(context, Choice.character("Tester"));
			checkSkin(context, FRIEND, "/idle");
			context.takeScreenshot("02-friend-skin-character-no-armor");

			// Every 3D character, quiet and talking.
			int shot = 3;
			for (String id : MODELS) {
				setChoice(context, Choice.character(id));
				checkRenderState(context, id, false);
				context.takeScreenshot(String.format("%02d-friend-%s-quiet", shot++, id.toLowerCase().replace(' ', '-')));
				checkNearWorld(context, id);
				try (Talking ignored = Talking.start(FRIEND)) {
					context.waitTicks(4);
					checkRenderState(context, id, true);
					context.takeScreenshot(String.format("%02d-friend-%s-talking", shot++, id.toLowerCase().replace(' ', '-')));
				}
				context.waitTicks(10);
			}

			// Far away, simpler copies are drawn. Zoomed in to see that they still look right.
			shot = 24;
			for (String id : List.of("Alien", "SpongeBob", "Robot")) {
				setChoice(context, Choice.character(id));
				for (double distance : new double[] {18.0, 34.0}) {
					context.runOnClient(client -> {
						Entity friend = client.level.getPlayerByUUID(FRIEND);
						Vec3 forward = Vec3.directionFromRotation(0.0F, client.player.getYRot());
						friend.setPos(client.player.getX() + forward.x * distance, client.player.getY(), client.player.getZ() + forward.z * distance);
						client.options.fov().set((int) Math.round(40 * 3.2 / distance));
					});
					context.waitTicks(5);
					context.takeScreenshot(String.format("%02d-friend-%s-far-%d", shot++, id.toLowerCase(), (int) distance));
				}
			}
			context.runOnClient(client -> {
				Entity friend = client.level.getPlayerByUUID(FRIEND);
				Vec3 forward = Vec3.directionFromRotation(0.0F, client.player.getYRot());
				friend.setPos(client.player.getX() + forward.x * 3.2, client.player.getY(), client.player.getZ() + forward.z * 3.2);
				client.options.fov().set(40);
			});
			context.waitTicks(5);

			// 3D characters blink every few seconds.
			setChoice(context, Choice.character("Frog"));
			context.waitFor(client -> friendRenderState(client).playercharacters$blink(), 200);
			check(true, "the frog blinks");
			context.takeScreenshot("18b-friend-frog-blinking");
			context.waitTicks(3);

			// Penguins waddle: the whole penguin rocks from side to side while it walks.
			setChoice(context, Choice.character("Penguin"));
			float[] rock = context.computeOnClient(client -> {
				CharacterRenderState state = friendRenderState(client);
				net.minecraft.client.renderer.entity.state.AvatarRenderState avatar = (net.minecraft.client.renderer.entity.state.AvatarRenderState) state;
				avatar.walkAnimationSpeed = 1.0F;
				avatar.walkAnimationPos = (float) (Math.PI / 2 / 0.6662);
				net.minecraft.client.model.player.PlayerModel model = ((net.minecraft.client.renderer.entity.player.AvatarRenderer<?>) client.getEntityRenderDispatcher()
					.getRenderer(client.level.getPlayerByUUID(FRIEND))).getModel();
				model.setupAnim(avatar);
				return new float[] {model.body.zRot, model.leftLeg.zRot};
			});
			float waddle = CharacterLibrary.get("Penguin").model().extras().waddleRadians();
			check(Math.abs(rock[0] - waddle) < 0.01 && waddle > 0.1F && Math.abs(rock[1] - rock[0]) < 0.2,
				"the penguin waddles (body tilted " + Math.toDegrees(rock[0]) + " degrees)");

			// Closer, from the side, looking a little down: shows the held sword and the open jaw.
			setChoice(context, Choice.character("Alien"));
			try (Talking ignored = Talking.start(FRIEND)) {
				context.waitTicks(4);
				context.runOnClient(client -> {
					client.options.fov().set(30);
					client.player.setXRot(9.0F);
					turnFriend(client, 50.0F);
				});
				context.waitTicks(2);
				context.takeScreenshot("19-friend-alien-talking-side");
				context.runOnClient(client -> {
					client.options.fov().set(40);
					client.player.setXRot(0.0F);
					turnFriend(client, 0.0F);
				});

				// "Toggle talking mouths" key (U).
				context.getInput().pressKey(InputConstants.KEY_U);
				context.waitTicks(10);
				check(!CharacterSettings.get().talkingMouths(), "U turned talking mouths off");
				checkRenderState(context, "Alien", false);
				context.takeScreenshot("20-mouths-off-while-talking");
				context.getInput().pressKey(InputConstants.KEY_U);
				context.waitTicks(3);
				check(CharacterSettings.get().talkingMouths(), "U turned talking mouths back on");

				// Skin characters still open their mouth too.
				setChoice(context, Choice.character("Tester"));
				checkSkin(context, FRIEND, "/talking");
				context.takeScreenshot("21-friend-skin-character-talking");
			}
			context.waitTicks(10);
			checkSkin(context, FRIEND, "/idle");

			// Farts, seen from the side: the character bends over and a cloud comes out of its butt.
			context.runOnClient(client -> {
				turnFriend(client, 90.0F);
				client.options.hideGui = true;
				client.player.setXRot(12.0F);
			});
			shot = 30;
			for (String id : List.of("Burger", "Robot", "Frog", "Alien", "Penguin", "SpongeBob", "Skinny Alien", "Blue", "White Queen", "Black Wolf", "Skibidi Toilet", "Tester")) {
				setChoice(context, Choice.character(id));
				context.runOnClient(client -> FartEffects.start(FRIEND));
				context.waitTicks(7);
				float bend = fartBend(context);
				check(bend > 0.8F, id + " bends over while farting (" + String.format("%.2f", bend) + ")");
				context.takeScreenshot(String.format("f%02d-friend-%s-fart", shot++, id.toLowerCase().replace(' ', '-')));
				context.waitTicks(25);
				check(fartBend(context) == 0.0F && !context.computeOnClient(client -> FartEffects.isFarting(FRIEND)), id + " stands up straight again");
			}
			// The middle finger, at us: the arm goes up, the held sword goes away, and the face gets angry.
			context.runOnClient(client -> turnFriend(client, 0.0F));
			shot = 40;
			for (String id : List.of("Burger", "Robot", "Frog", "Alien", "Penguin", "SpongeBob", "Skinny Alien", "Blue", "White Queen", "Black Wolf", "Skibidi Toilet", "Tester")) {
				setChoice(context, Choice.character(id));
				context.runOnClient(client -> MiddleFingerEmote.start(FRIEND));
				context.waitTicks(8);
				boolean[] seen = context.computeOnClient(client -> {
					CharacterRenderState state = friendRenderState(client);
					net.minecraft.client.renderer.entity.state.AvatarRenderState avatar = (net.minecraft.client.renderer.entity.state.AvatarRenderState) state;
					return new boolean[] {state.playercharacters$middleFinger() > 0.95F, state.playercharacters$mad(), avatar.rightHandItemState.isEmpty()};
				});
				check(seen[0] && seen[1] && seen[2], id + " shows the middle finger, looks mad and puts the sword away");
				context.takeScreenshot(String.format("m%02d-friend-%s-middle-finger", shot++, id.toLowerCase().replace(' ', '-')));
				context.waitTicks(56);
				check(!context.computeOnClient(client -> MiddleFingerEmote.isActive(FRIEND)), id + " calms down again");
			}
			// The penguin smokes: a thin line of smoke rises from its cigarette.
			setChoice(context, Choice.character("Penguin"));
			int puffs = context.computeOnClient(client -> CigaretteSmoke.puffCount());
			context.runOnClient(client -> {
				client.options.fov().set(20);
				client.player.setXRot(6.0F);
			});
			int fromTip = context.computeOnClient(client -> CigaretteSmoke.fromDrawnTipCount());
			context.waitTicks(40);
			check(context.computeOnClient(client -> CigaretteSmoke.puffCount()) > puffs + 10, "smoke rises from the penguin's cigarette");
			check(context.computeOnClient(client -> CigaretteSmoke.fromDrawnTipCount()) > fromTip + 5, "the smoke comes out where the cigarette is drawn");
			context.takeScreenshot("49-friend-penguin-smoking");
			context.runOnClient(client -> client.options.fov().set(40));
			checkElbowsAndFingers(context);

			// Emotes on the friend: 3D characters and a skin, with music for the dances.
			context.runOnClient(client -> client.player.setXRot(8.0F));
			shot = 70;
			int notesBefore = context.computeOnClient(client -> EmotePlayer.notesPlayed());
			// Character, emote, and optionally: ticks to wait for the moment the picture shows, degrees the friend turns away,
			// and the field of view for the picture.
			String[][] emoteShots = {{"Alien", "default_dance", "31", "35", "52"}, {"Blue", "six_seven"}, {"SpongeBob", "floss"}, {"Robot", "robot"}, {"Penguin", "dab"},
				{"Frog", "griddy", "40", "35"}, {"Burger", "jumping_jacks"}, {"Skinny Alien", "zombie"}, {"Tester", "wave"}, {"Alien", "push_ups"},
				{"SpongeBob", "sit"}, {"Blue", "heart"}, {"Tester", "air_guitar"}, {"Robot", "spin"}, {"Black Wolf", "floss"}, {"White Queen", "hype"},
				{"Black Wolf", "sit"}, {"Skibidi Toilet", "robot"}};
			for (String[] emoteShot : emoteShots) {
				setChoice(context, Choice.character(emoteShot[0]));
				Emote emote = Emotes.byId(emoteShot[1]);
				float turn = emoteShot.length > 3 ? Float.parseFloat(emoteShot[3]) : 0.0F;
				context.runOnClient(client -> {
					client.particleEngine.clearParticles();
					turnFriend(client, turn);
					EmotePlayer.start(client.level.getPlayerByUUID(FRIEND), emote);
				});
				context.waitTicks(emote == Emotes.SPIN ? 16 : 14);
				float weight = context.computeOnClient(client -> {
					EmotePose pose = friendRenderState(client).playercharacters$emote();
					return pose == null ? 0.0F : pose.weight;
				});
				check(context.computeOnClient(client -> EmotePlayer.playing(FRIEND)) == emote && weight > 0.95F,
					emoteShot[0] + " does the " + emoteShot[1] + " emote (" + String.format("%.2f", weight) + ")");
				if (emoteShot.length > 4) {
					context.runOnClient(client -> client.options.fov().set(Integer.parseInt(emoteShot[4])));
				}
				if (emoteShot.length > 2) {
					context.waitTicks(Integer.parseInt(emoteShot[2]));
				}
				context.takeScreenshot(String.format("%02d-friend-%s-%s", shot++, emoteShot[0].toLowerCase().replace(' ', '-'), emoteShot[1]));
				context.runOnClient(client -> {
					EmotePlayer.stop(FRIEND);
					turnFriend(client, 0.0F);
					client.options.fov().set(40);
				});
				context.waitTicks(8);
				check(context.computeOnClient(client -> EmotePlayer.playing(FRIEND)) == null, emoteShot[0] + " stops the emote");
			}
			int notes = context.computeOnClient(client -> EmotePlayer.notesPlayed()) - notesBefore;
			check(notes > 15, "the dances play their music (" + notes + " notes)");
			check(Emotes.all().size() >= 30, "there are " + Emotes.all().size() + " emotes");
			// A "/me waves" from another player makes their character wave.
			context.runOnClient(client -> EmoteChat.onChat(FRIEND, "waves"));
			context.waitTicks(2);
			check(context.computeOnClient(client -> EmotePlayer.playing(FRIEND)) == Emotes.WAVE, "\"/me waves\" from another player makes them wave");
			context.waitTicks(55);
			checkWalkingEmotes(context);
			checkFourLegsAndRifle(context, world);
			checkOwnMusic(context);
			context.runOnClient(client -> client.player.setXRot(0.0F));
			context.runOnClient(client -> {
				client.options.hideGui = false;
				client.player.setXRot(0.0F);
			});
			setChoice(context, Choice.character("Alien"));
			context.waitTicks(5);
			checkRenderState(context, "Alien", false);

			// Both keys are listed in Options > Controls > Key Binds, where they can be changed.
			check(context.computeOnClient(client -> Arrays.stream(client.options.keyMappings)
				.filter(key -> key.getName().startsWith("key.playercharacters.")).count()) == 3, "all three keys are in the Key Binds menu");

			// "Open character menu" key (K).
			context.getInput().pressKey(InputConstants.KEY_K);
			context.waitForScreen(CharacterMenuScreen.class);
			check(context.computeOnClient(client -> client.screen.children().stream()
				.anyMatch(child -> child instanceof CycleButton<?> button && button.getMessage().getString().startsWith("Farts: ON"))),
				"the menu has the Farts button");
			context.takeScreenshot("50-menu");

			// Click our own row's button, pick the Burger in the picker, press Choose.
			clickWidget(context, client -> {
				ContainerObjectSelectionList<?> list = find(client.screen.children(), ContainerObjectSelectionList.class);
				return (AbstractWidget) list.children().getFirst().children().getFirst();
			});
			context.waitForScreen(CharacterPickerScreen.class);
			clickWidget(context, client -> {
				ObjectSelectionList<?> list = find(client.screen.children(), ObjectSelectionList.class);
				for (ObjectSelectionList.Entry<?> entry : list.children()) {
					if (entry.getNarration().getString().contains("Burger")) {
						return new Area(entry.getX(), entry.getY(), entry.getWidth(), entry.getHeight());
					}
				}
				throw new AssertionError("Burger is not in the picker");
			});
			context.waitTicks(3);
			context.takeScreenshot("51-picker-burger-preview");
			context.clickScreenButton("playercharacters.picker.choose");
			context.waitForScreen(CharacterMenuScreen.class);
			UUID self = context.computeOnClient(client -> client.player.getUUID());
			check(context.computeOnClient(client -> CharacterSettings.get().choiceFor(self)).equals(Choice.character("Burger")), "picker saved Burger for us");
			context.runOnClient(PlayerCharactersClientGameTest::checkLocalSelections);
			context.clickScreenButton("playercharacters.menu.reload");
			context.waitTicks(2);
			check(CharacterLibrary.all().size() == MODELS.size() + 1 && CharacterLibrary.problems().isEmpty(), "menu reload keeps all twelve characters without problems");
			context.takeScreenshot("52-menu-after-choosing");
			checkGraphicsMenu(context);
			context.setScreen(() -> null);

			// Ourselves in third person. The friend would block the camera, so remove them first.
			context.runOnClient(client -> {
				client.level.removeEntity(client.level.getPlayerByUUID(FRIEND).getId(), Entity.RemovalReason.DISCARDED);
				client.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TORCH));
				client.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
			});
			try (Talking ignored = Talking.start(self)) {
				context.waitTicks(4);
				context.takeScreenshot("53-self-burger-talking");
			}

			// Typing "fart" in chat makes you fart. From behind, you see it come out.
			context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
			context.waitTicks(5);
			int before = context.computeOnClient(client -> FartEffects.startedCount());
			context.runOnClient(client -> client.player.connection.sendChat("I really need to fart"));
			context.waitFor(client -> FartEffects.startedCount() > before, 100);
			check(context.computeOnClient(client -> FartEffects.isFarting(self)), "typing \"fart\" in chat made our character fart");
			context.waitTicks(7);
			context.takeScreenshot("54-self-fart-from-chat");
			context.waitTicks(30);

			// Typing "fuck you" does the middle finger. From the front, you see it.
			context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			int fingersBefore = context.computeOnClient(client -> MiddleFingerEmote.startedCount());
			context.runOnClient(client -> client.player.connection.sendChat("well fuck you then"));
			context.waitFor(client -> MiddleFingerEmote.startedCount() > fingersBefore, 100);
			check(context.computeOnClient(client -> MiddleFingerEmote.isActive(self)), "typing \"fuck you\" in chat made our character show the middle finger");
			context.waitTicks(8);
			context.takeScreenshot("55-self-middle-finger-from-chat");
			context.waitTicks(60);
			int fingersBeforeOff = context.computeOnClient(client -> MiddleFingerEmote.startedCount());
			context.runOnClient(client -> client.player.connection.sendChat("oh just f off"));
			context.waitFor(client -> MiddleFingerEmote.startedCount() > fingersBeforeOff, 100);
			check(true, "typing \"f off\" in chat made our character show the middle finger");
			context.waitTicks(68);
			context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));

			// With farts turned off in the menu, nothing happens.
			context.runOnClient(client -> {
				CharacterSettings.get().setFartDetection(false);
				CharacterSettings.get().setMiddleFinger(false);
			});
			int whileOff = context.computeOnClient(client -> FartEffects.startedCount());
			context.runOnClient(client -> client.player.connection.sendChat("fart"));
			context.runOnClient(client -> client.player.connection.sendChat("fuck you"));
			context.waitTicks(40);
			check(context.computeOnClient(client -> FartEffects.startedCount()) == whileOff, "no fart while farts are turned off");
			check(!context.computeOnClient(client -> MiddleFingerEmote.isActive(self)), "no middle finger while it is turned off");
			context.runOnClient(client -> {
				CharacterSettings.get().setFartDetection(true);
				CharacterSettings.get().setMiddleFinger(true);
			});
			context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));

			// Real audio through Simple Voice Chat, when it is installed in the test game: mouths move, and saying "fart"
			// does nothing anymore (the emotes aren't voice activated).
			if (FabricLoader.getInstance().isModLoaded("voicechat")) {
				context.waitTicks(10);
				int fartsBeforeVoice = context.computeOnClient(client -> FartEffects.startedCount());
				VoiceChatCheck.run(context, world, self, () -> context.takeScreenshot("56-voice-chat-self-talking"));
				check(context.computeOnClient(client -> FartEffects.startedCount()) == fartsBeforeVoice, "voice chat doesn't start farts");
			} else {
				System.out.println("[playercharacters-test] Simple Voice Chat not installed, skipping the voice chat check");
			}
			// First person: a 3D character sees its own arm, and its own emotes.
			context.runOnClient(client -> {
				client.options.setCameraType(CameraType.FIRST_PERSON);
				client.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
				client.player.setXRot(15.0F);
				client.gui.getChat().clearMessages(false); // the chat typed above would cover the arm in the pictures
			});
			for (String id : MODELS) {
				context.runOnClient(client -> CharacterSettings.get().setChoice(self, client.getUser().getName(), Choice.character(id)));
				checkFirstPersonTiers(context, id);
			}
			shot = 60;
			for (String id : List.of("Alien", "Blue", "Penguin", "White Queen", "Black Wolf", "Skibidi Toilet", "Tester")) {
				context.runOnClient(client -> CharacterSettings.get().setChoice(self, client.getUser().getName(), Choice.character(id)));
				if (id.equals("Tester")) {
					int arms = context.computeOnClient(client -> FirstPersonHands.armsDrawn());
					context.waitTicks(6);
					check(context.computeOnClient(client -> FirstPersonHands.armsDrawn()) == arms, "in first person, a skin character keeps Minecraft's arm");
				} else {
					int sampled = context.computeOnClient(client -> checkPunch(client.player, id));
					// Let the real swing finish and a normal game frame replace our isolated test submissions before the screenshot.
					context.waitFor(client -> !client.player.swinging && FirstPersonHands.armsDrawn() > sampled && FirstPersonHands.lastHandPose().curl[2] < 0.4F, 40);
				}
				context.takeScreenshot(String.format("%02d-first-person-%s-arm", shot++, id.toLowerCase().replace(' ', '-')));
				int fingers = context.computeOnClient(client -> FirstPersonHands.fingersDrawn());
				context.runOnClient(client -> MiddleFingerEmote.start(self));
				context.waitTicks(8);
				check(context.computeOnClient(client -> FirstPersonHands.fingersDrawn()) > fingers, "in first person, " + id + " sees its own middle finger");
				context.takeScreenshot(String.format("%02d-first-person-%s-middle-finger", shot++, id.toLowerCase().replace(' ', '-')));
				context.waitTicks(56);
			}
			int frames = context.computeOnClient(client -> FartScreen.framesDrawn());
			context.runOnClient(client -> FartEffects.start(self));
			context.waitTicks(10);
			check(context.computeOnClient(client -> FartScreen.isShowing()) && context.computeOnClient(client -> FartScreen.framesDrawn()) > frames,
				"farting in first person turns the screen green");
			context.takeScreenshot(String.format("%02d-first-person-fart-screen", shot++));
			context.waitTicks(60);
			check(!context.computeOnClient(client -> FartScreen.isShowing()), "the green screen goes away again");

			// The emote wheel (B): scroll to the next emote and click it. In first person, the camera turns to watch it.
			context.runOnClient(client -> CharacterSettings.get().setChoice(self, client.getUser().getName(), Choice.character("Blue")));
			int cold = context.computeOnClient(client -> EmoteIconRenderer.drawnCount());
			context.getInput().pressKey(InputConstants.KEY_B);
			context.waitForScreen(EmoteWheelScreen.class);
			double[] middle = context.computeOnClient(client -> new double[] {client.getWindow().getScreenWidth() / 2.0, client.getWindow().getScreenHeight() / 2.0});
			context.getInput().setCursorPos(middle[0], middle[1]);
			context.waitTicks(20);
			context.getInput().pressKey(InputConstants.KEY_3);
			check(context.computeOnClient(client -> ((EmoteWheelScreen) client.screen).selected()) == Emotes.all().get(2)
				&& context.computeOnClient(client -> EmotePlayer.playing(self)) == null, "number key 3 highlights slot 3 without playing it");
			context.getInput().pressKey(InputConstants.KEY_1);
			context.takeScreenshot("80-emote-wheel");
			int iconsDrawn = context.computeOnClient(client -> EmoteIconRenderer.drawnCount());
			check(context.computeOnClient(client -> ((EmoteWheelScreen) client.screen).iconsShown()) == 8 && iconsDrawn - cold >= 8,
				"the wheel submits all 8 slices (" + (iconsDrawn - cold) + " new frozen draws since opening)");
			context.waitTicks(10);
			checkWarmSlices(context, iconsDrawn, "the wheel's pictures are drawn once, not every frame");
			Emote firstChoice = context.computeOnClient(client -> ((EmoteWheelScreen) client.screen).selected());
			context.getInput().scroll(-1);
			context.waitTicks(10);
			Emote chosen = context.computeOnClient(client -> ((EmoteWheelScreen) client.screen).selected());
			check(firstChoice == Emotes.all().getFirst() && chosen != firstChoice && Emotes.all().indexOf(chosen) == Emotes.all().indexOf(firstChoice) + 1,
				"scrolling chose the next emote: " + chosen.id());
			checkWarmSlices(context, iconsDrawn, "changing the highlighted emote reuses all eight warm slices");
			context.takeScreenshot("81-emote-wheel-scrolled");
			for (int i = 0; i < 9; i++) {
				context.getInput().scroll(-1); // past the end of the page
			}
			context.waitTicks(5);
			check(context.computeOnClient(client -> Emotes.all().indexOf(((EmoteWheelScreen) client.screen).selected())) == Emotes.all().indexOf(chosen) + 9,
				"scrolling on goes to the next page");
			context.takeScreenshot("82-emote-wheel-page-2");
			int pageTwo = context.computeOnClient(client -> EmoteIconRenderer.drawnCount());
			check(pageTwo == iconsDrawn + 8 && context.computeOnClient(client -> ((EmoteWheelScreen) client.screen).iconsShown()) == 8,
				"page two draws exactly eight new frozen slices");
			context.waitTicks(10);
			checkWarmSlices(context, pageTwo, "page two also reuses its eight warm slices");
			for (int i = 0; i < 9; i++) {
				context.getInput().scroll(1);
			}
			context.waitTicks(3);
			context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
			context.waitFor(client -> client.screen == null, 40);
			context.waitTicks(16);
			check(context.computeOnClient(client -> EmotePlayer.playing(self)) == chosen
				&& context.computeOnClient(client -> client.options.getCameraType()) == CameraType.THIRD_PERSON_FRONT,
				"clicking played " + chosen.id() + ", watched from the front");
			context.takeScreenshot("83-self-emote-from-wheel");
			// Walking keeps the emote going, and the camera goes behind you. Sneaking stops it, and you are back in first person.
			context.getInput().holdKey(options -> options.keyUp);
			context.waitTicks(12);
			check(context.computeOnClient(client -> EmotePlayer.playing(self)) == chosen
				&& context.computeOnClient(client -> client.options.getCameraType()) == CameraType.THIRD_PERSON_BACK,
				"walking keeps " + chosen.id() + " going, watched from behind");
			context.takeScreenshot("84-self-emote-walking");
			context.getInput().releaseKey(options -> options.keyUp);
			context.getInput().holdKey(options -> options.keyShift);
			context.waitTicks(4);
			check(context.computeOnClient(client -> EmotePlayer.playing(self)) == null, "sneaking stops the emote");
			context.getInput().releaseKey(options -> options.keyShift);
			context.waitTicks(10);
			check(context.computeOnClient(client -> client.options.getCameraType()) == CameraType.FIRST_PERSON, "back to first person after the emote");
			// The wheel with the wolf and the queen.
			for (String id : List.of("Black Wolf", "White Queen")) {
				context.runOnClient(client -> CharacterSettings.get().setChoice(self, client.getUser().getName(), Choice.character(id)));
				context.getInput().pressKey(InputConstants.KEY_B);
				context.waitForScreen(EmoteWheelScreen.class);
				context.waitTicks(15);
				context.takeScreenshot("85-emote-wheel-" + id.toLowerCase().replace(' ', '-'));
				if (id.equals("Black Wolf")) {
					checkUltraWheel(context, id);
					int slot = context.computeOnClient(client -> Emotes.all().indexOf(((EmoteWheelScreen) client.screen).selected()));
					context.getInput().pressKey(InputConstants.KEY_RIGHT);
					check(context.computeOnClient(client -> Emotes.all().indexOf(((EmoteWheelScreen) client.screen).selected())) == slot + 8,
						"right arrow keeps the selected slot on the next wheel page");
					context.getInput().pressKey(InputConstants.KEY_LEFT);
					check(context.computeOnClient(client -> Emotes.all().indexOf(((EmoteWheelScreen) client.screen).selected())) == slot,
						"left arrow restores the original wheel selection");
					context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
				} else {
					context.getInput().pressKey(InputConstants.KEY_ESCAPE);
				}
				context.waitFor(client -> client.screen == null, 40);
				check(context.computeOnClient(client -> EmotePlayer.playing(self)) == null, "closing the " + id + " wheel cancels without playing");
			}
			// Typing "/me does the Robot" goes through the server and comes back as an emote message.
			context.runOnClient(client -> client.player.connection.sendCommand("me does the Robot"));
			context.waitFor(client -> EmotePlayer.playing(self) == Emotes.ROBOT, 100);
			check(true, "\"/me does the Robot\" makes our character do the Robot");
			context.runOnClient(client -> EmotePlayer.stop(self));
			context.waitTicks(10);
			context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
			context.runOnClient(client -> CharacterSettings.get().setChoice(self, client.getUser().getName(), Choice.character("Tester")));

			String saved = readString(settingsFile());
			JsonObject json = JsonParser.parseString(saved).getAsJsonObject(), players = json.getAsJsonObject("players");
			check(players.getAsJsonObject(self.toString()).get("character").getAsString().equals("character:Tester")
				&& players.getAsJsonObject(FRIEND.toString()).get("character").getAsString().equals("character:Alien")
				&& json.get("fartDetection").getAsBoolean() && json.get("middleFinger").getAsBoolean()
				&& json.get("modelGraphics").getAsString().equals("medium") && !json.has("othersPicks"),
				"choices saved to playercharacters.json:\n" + saved);
		}
	}

	/**
	 * With -Dplayercharacters.test.quick: only screenshots of every character's arm in first person (empty hand and
	 * middle finger), for checking how they look without running everything.
	 */
	private static void quickLook(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("time set noon");
			world.getClientWorld().waitForChunksRender();
			UUID self = context.computeOnClient(client -> client.player.getUUID());
			context.runOnClient(client -> {
				client.options.setCameraType(CameraType.FIRST_PERSON);
				client.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
				client.player.setXRot(15.0F);
			});
			for (String id : MODELS) {
				context.runOnClient(client -> CharacterSettings.get().setChoice(self, client.getUser().getName(), Choice.character(id)));
				context.waitTicks(4);
				context.takeScreenshot("q-" + id.toLowerCase().replace(' ', '-') + "-arm");
				context.runOnClient(client -> client.player.swing(InteractionHand.MAIN_HAND));
				context.waitTicks(2);
				context.takeScreenshot("q-" + id.toLowerCase().replace(' ', '-') + "-punch");
				context.waitTicks(6);
				context.runOnClient(client -> MiddleFingerEmote.start(self));
				context.waitTicks(8);
				context.takeScreenshot("q-" + id.toLowerCase().replace(' ', '-') + "-finger");
				context.waitTicks(56);
			}
		}
	}

	/**
	 * With -Dplayercharacters.test.quick=emotes: screenshots of emotes on the friend, for checking how they look. The
	 * environment variables PC_CHARS (characters, comma separated, "Tester" for a skin), PC_EMOTES (emote ids, or "all")
	 * and PC_TURN (degrees the friend turns away) choose what; each picture is taken at the emote's picture moment
	 * (its icon time), or PC_AT seconds in.
	 */
	private static void emoteSheet(ClientGameTestContext context) {
		String chars = System.getenv().getOrDefault("PC_CHARS", "Alien");
		String emotes = System.getenv().getOrDefault("PC_EMOTES", "all");
		float turn = Float.parseFloat(System.getenv().getOrDefault("PC_TURN", "30"));
		String at = System.getenv("PC_AT");
		addSkinCharacter(context);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("time set noon");
			world.getServer().runCommand("weather clear");
			world.getClientWorld().waitForChunksRender();
			context.runOnClient(client -> {
				client.options.fov().set(50);
				client.options.hideGui = true;
				client.player.setXRot(6.0F);
			});
			context.runOnClient(PlayerCharactersClientGameTest::spawnFriend);
			context.runOnClient(client -> {
				Player friend = client.level.getPlayerByUUID(FRIEND);
				for (EquipmentSlot slot : EquipmentSlot.values()) {
					friend.setItemSlot(slot, ItemStack.EMPTY);
				}
			});
			context.waitTicks(10);
			List<Emote> list = emotes.equals("all") ? Emotes.all() : Arrays.stream(emotes.split(",")).map(id -> Emotes.byId(id.strip())).toList();
			for (String id : chars.split(",")) {
				String character = id.strip();
				setChoice(context, character.equals("own") ? Choice.OWN_SKIN : Choice.character(character));
				for (Emote emote : list) {
					if (emote.kind() == Emote.Kind.FART) {
						continue;
					}
					context.runOnClient(client -> {
						client.particleEngine.clearParticles();
						turnFriend(client, turn);
						if (emote.kind() == Emote.Kind.MIDDLE_FINGER) {
							MiddleFingerEmote.start(FRIEND);
						} else {
							EmotePlayer.start(client.level.getPlayerByUUID(FRIEND), emote);
						}
					});
					context.waitTicks(Math.max(8, Math.round((at != null ? Float.parseFloat(at) : emote.iconTime()) * 20.0F)));
					context.takeScreenshot("e-" + character.toLowerCase(Locale.ROOT).replace(' ', '-') + "-" + emote.id());
					context.runOnClient(client -> EmotePlayer.stop(FRIEND));
					context.waitTicks(10);
				}
			}
		}
	}

	/**
	 * With -Dplayercharacters.test.quick=bench: how much drawing each character costs. The friend stands 3 blocks in front
	 * of us as each character in turn; prints the corners written per frame, the time our code spends writing them, and
	 * the frame rate.
	 */
	private static void benchmark(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(true).create()) {
			world.getServer().runCommand("time set noon");
			world.getServer().runCommand("weather clear");
			world.getServer().runCommand("execute positioned 0.5 0 0.5 positioned over motion_blocking run tp @a ~ ~ ~ 0 0");
			context.waitTicks(30);
			world.getClientWorld().waitForChunksRender();
			context.runOnClient(client -> {
				client.options.fov().set(70);
				client.options.framerateLimit().set(260);
				client.options.enableVsync().set(false);
				client.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED); // no 30 fps limit when nobody touches the keys
				client.options.hideGui = true;
			});
			context.runOnClient(PlayerCharactersClientGameTest::spawnFriend);
			context.runOnClient(client -> {
				Player friend = client.level.getPlayerByUUID(FRIEND);
				for (EquipmentSlot slot : EquipmentSlot.values()) {
					friend.setItemSlot(slot, ItemStack.EMPTY);
				}
			});
			context.waitTicks(10);
			// One counter at the end of the world pass, independent of model submissions. Never count screenshots in a sample.
			long[] worldFrames = {0};
			context.runOnClient(client -> {
				net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.END_MAIN.register(render -> worldFrames[0]++);
				System.out.printf(Locale.ROOT, "BENCH_ENV renderer=%s framebuffer=%dx%d observer=%s friend=%s cameraDistance=%.3f fov=%d limit=%d vsync=%s%n",
					com.mojang.blaze3d.systems.RenderSystem.getDevice().getImplementationInformation(), client.getWindow().getWidth(), client.getWindow().getHeight(),
					client.player.position(), client.level.getPlayerByUUID(FRIEND).position(), client.gameRenderer.getMainCamera().position().distanceTo(client.level.getPlayerByUUID(FRIEND).position()),
					client.options.fov().get(), client.options.framerateLimit().get(), client.options.enableVsync().get());
			});
			java.util.function.Supplier<long[]> counters = () -> context.computeOnClient(client -> new long[] {
				System.nanoTime(), worldFrames[0], CharacterModelRenderer.submitCount(), CharacterModelRenderer.emittedVertices(), CharacterModelRenderer.emitNanos()});
			List<String> ids = Arrays.stream(System.getenv().getOrDefault("PC_CHARS", "Black Wolf,Burger,Skibidi Toilet,Alien,Robot,Frog,Penguin,SpongeBob,Skinny Alien,Blue,White Queen,own skin").split(",")).map(String::strip).toList();
			// Opt in with PC_BENCH_TIERS=high,ultra; keep the ordinary benchmark's existing tier order.
			List<ModelGraphics> qualities = Arrays.stream(System.getenv().getOrDefault("PC_BENCH_TIERS", "high,low,medium").split(",", -1))
				.map(s -> ModelGraphics.valueOf(s.strip().toUpperCase(Locale.ROOT))).toList();
			int ticks = Integer.parseInt(System.getenv().getOrDefault("PC_BENCH_TICKS", "50"));
			for (String id : ids) {
				boolean skin = id.equals("own skin");
				setChoice(context, skin ? Choice.OWN_SKIN : Choice.character(id));
				String resolved = context.computeOnClient(client -> {
					PlayerCharacter drawn = friendRenderState(client).playercharacters$character();
					return drawn == null ? "own skin" : drawn.id();
				});
				check(resolved.equals(id), "benchmark friend resolves to " + id);
				List<ModelGraphics> tiers = skin ? List.of(qualities.getFirst()) : qualities;
				// Warm every mesh, then measure forward and reverse. Configuration writes happen outside the timed window.
				for (int round = 0; round <= 2; round++) {
					for (ModelGraphics quality : round == 2 ? tiers.reversed() : tiers) {
						context.runOnClient(client -> CharacterSettings.get().setModelGraphics(quality));
						boolean nearUltra = !skin && quality == ModelGraphics.ULTRA;
						int revision = 0;
						if (nearUltra) {
							// Let real draws request the companion. A timeout or a High fallback is not an Ultra result.
							CharacterModel root = CharacterLibrary.get(id).model();
							context.waitFor(client -> root.ultraStatus() == CharacterModel.UltraStatus.READY || root.ultraStatus() == CharacterModel.UltraStatus.UNAVAILABLE, 400);
							revision = context.computeOnClient(client -> {
								double distanceSq = ((EntityRenderState) friendRenderState(client)).distanceToCameraSq;
								check(root.ultraStatus() == CharacterModel.UltraStatus.READY && distanceSq <= 16 * 16 && root.forDistance(distanceSq, quality) != root,
									"benchmark needs ready near Ultra (not High fallback) for " + id + ": " + root.ultraStatus());
								return root.ultraRevision();
							});
						}
						context.waitTicks(round == 0 || tiers.contains(ModelGraphics.ULTRA) ? 24 : 8);
						if (round == 0) continue;
						long[] a = counters.get();
						context.waitTicks(ticks);
						long[] b = counters.get();
						long ns = b[0] - a[0], frames = b[1] - a[1], submits = b[2] - a[2], vertices = b[3] - a[3], writeNs = b[4] - a[4];
						if (ns <= 0 || frames < 2 || (skin ? submits != 0 || vertices != 0 || writeNs != 0 : submits <= 0 || submits != frames || vertices <= 0 || writeNs <= 0)) {
							throw new AssertionError("Invalid benchmark sample: " + id + "/" + quality + ": frames=" + frames + ", submits=" + submits + ", vertices=" + vertices + ", writeNs=" + writeNs);
						}
						if (nearUltra) {
							CharacterModel root = CharacterLibrary.get(id).model();
							check(root.ultraStatus() == CharacterModel.UltraStatus.READY && root.ultraRevision() == revision, "Ultra mesh stayed resident in sample for " + id);
						}
						System.out.printf(Locale.ROOT, "BENCH_ROW char=%s tier=%s repeat=%d ns=%d frames=%d submits=%d vertices=%d writeNs=%d fps=%.2f cornersPerSubmit=%.1f writeMsPerSubmit=%.4f ultraRevision=%d%n",
							id, skin ? "control" : quality.id(), round, ns, frames, submits, vertices, writeNs, frames * 1e9 / ns,
							submits == 0 ? 0 : (double) vertices / submits, submits == 0 ? 0 : writeNs / 1e6 / submits, revision);
					}
				}
			}
		}
	}

	/**
	 * Arms bend at the elbow and hands make shapes: on a 3D character (whose arm's corners really move), on Minecraft's
	 * own model (drawn again bent, unless armor is in the way), and for the middle finger made with the hand's fingers.
	 */
	private static void checkElbowsAndFingers(ClientGameTestContext context) {
		setChoice(context, Choice.character("Alien"));
		context.runOnClient(client -> EmotePlayer.start(client.level.getPlayerByUUID(FRIEND), Emotes.FLEX));
		context.waitTicks(14);
		float[] flex = context.computeOnClient(client -> {
			CharacterRenderState state = friendRenderState(client);
			friendModel(client).setupAnim((net.minecraft.client.renderer.entity.state.AvatarRenderState) state);
			com.playercharacters.render.ArmPose right = state.playercharacters$arm(true);
			com.playercharacters.render.ArmPose left = state.playercharacters$arm(false);
			CharacterModel.ArmRig rig = CharacterLibrary.get("Alien").model().extras().rightRig();
			com.playercharacters.render.ArmBender bender = com.playercharacters.render.ArmBender.of(rig, right, true);
			org.joml.Vector3f hand = CharacterLibrary.get("Alien").model().part(CharacterModel.Bone.RIGHT_ARM).hand();
			float moved = bender == null ? 0.0F : bender.handPoint(hand, new org.joml.Vector3f()).distance(hand);
			return new float[] {right.bend, left.bend, right.curl[1], moved};
		});
		check(flex[0] > 1.2F && flex[1] > 1.2F && flex[2] > 0.9F && flex[3] > 0.2F,
			"flexing bends both elbows (" + flex[0] + ", " + flex[1] + " radians), makes fists (" + flex[2] + ") and moves the hand " + flex[3] + " blocks");
		context.runOnClient(client -> EmotePlayer.stop(FRIEND));
		context.waitTicks(8);

		setChoice(context, Choice.character("Robot"));
		context.runOnClient(client -> EmotePlayer.start(client.level.getPlayerByUUID(FRIEND), Emotes.HEADBANG));
		context.waitTicks(14);
		float[] horns = context.computeOnClient(client -> {
			CharacterRenderState state = friendRenderState(client);
			friendModel(client).setupAnim((net.minecraft.client.renderer.entity.state.AvatarRenderState) state);
			com.playercharacters.render.ArmPose right = state.playercharacters$arm(true);
			return new float[] {right.curl[1], right.curl[2], right.curl[4]};
		});
		check(horns[0] < 0.1F && horns[1] > 0.9F && horns[2] < 0.1F, "headbanging makes rock horns: index and little finger out, middle curled "
			+ Arrays.toString(horns));
		context.runOnClient(client -> EmotePlayer.stop(FRIEND));
		context.waitTicks(8);

		// The middle finger with the hand's own fingers: the forearm up, only the middle finger out.
		setChoice(context, Choice.character("Frog"));
		context.runOnClient(client -> MiddleFingerEmote.start(FRIEND));
		context.waitTicks(8);
		float[] finger = context.computeOnClient(client -> {
			CharacterRenderState state = friendRenderState(client);
			friendModel(client).setupAnim((net.minecraft.client.renderer.entity.state.AvatarRenderState) state);
			com.playercharacters.render.ArmPose right = state.playercharacters$arm(true);
			return new float[] {right.bend, right.curl[1], right.curl[2]};
		});
		check(finger[0] > 1.3F && finger[1] > 0.9F && finger[2] < 0.0F, "the frog shows the middle finger with its own fingers " + Arrays.toString(finger));
		context.waitTicks(56);

		// Minecraft's own model: with a chestplate the arms stay straight (and point where the hands would be); without one
		// they are drawn bent.
		setChoice(context, Choice.OWN_SKIN);
		context.runOnClient(client -> EmotePlayer.start(client.level.getPlayerByUUID(FRIEND), Emotes.FLEX));
		context.waitTicks(14);
		float[] armored = vanillaArm(context);
		check(armored[0] == 1.0F && armored[1] == 0.0F, "in a chestplate, the arms stay straight " + Arrays.toString(armored));
		ItemStack chestplate = context.computeOnClient(client -> client.level.getPlayerByUUID(FRIEND).getItemBySlot(EquipmentSlot.CHEST));
		context.runOnClient(client -> client.level.getPlayerByUUID(FRIEND).setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY));
		context.waitTicks(3);
		float[] bare = vanillaArm(context);
		check(bare[0] == 0.0F && bare[1] > 1.2F, "without one, Minecraft's arm is drawn bent at the elbow " + Arrays.toString(bare));
		context.takeScreenshot("95-friend-own-skin-flex");
		context.runOnClient(client -> {
			EmotePlayer.stop(FRIEND);
			client.level.getPlayerByUUID(FRIEND).setItemSlot(EquipmentSlot.CHEST, chestplate);
		});
		context.waitTicks(8);
	}

	/** The friend's right arm in Minecraft's model: its size (0 when it is hidden to be drawn bent) and its elbow's bend. */
	private static float[] vanillaArm(ClientGameTestContext context) {
		return context.computeOnClient(client -> {
			CharacterRenderState state = friendRenderState(client);
			net.minecraft.client.model.player.PlayerModel model = friendModel(client);
			model.setupAnim((net.minecraft.client.renderer.entity.state.AvatarRenderState) state);
			return new float[] {model.rightArm.xScale, state.playercharacters$arm(true).bend};
		});
	}

	/** Emotes go on while walking, running and jumping; sneaking stops them. While walking the legs walk, unless the emote moves them itself. */
	private static void checkWalkingEmotes(ClientGameTestContext context) {
		setChoice(context, Choice.character("Alien"));
		context.runOnClient(client -> EmotePlayer.start(client.level.getPlayerByUUID(FRIEND), Emotes.DEFAULT_DANCE));
		context.waitTicks(10);
		float[] legs = context.computeOnClient(client -> {
			net.minecraft.client.renderer.entity.state.AvatarRenderState avatar = (net.minecraft.client.renderer.entity.state.AvatarRenderState) friendRenderState(client);
			net.minecraft.client.model.player.PlayerModel model = friendModel(client);
			avatar.walkAnimationPos = 0.0F;
			avatar.walkAnimationSpeed = 1.0F;
			model.setupAnim(avatar);
			return new float[] {model.rightLeg.xRot, model.rightArm.xRot};
		});
		check(Math.abs(legs[0] - 1.4F) < 0.15F, "while walking, the legs walk instead of dancing (" + legs[0] + ")");
		context.runOnClient(client -> {
			Entity friend = client.level.getPlayerByUUID(FRIEND);
			friend.setPos(friend.getX() + 1.5, friend.getY() + 0.6, friend.getZ()); // walked a bit and jumped
		});
		context.waitTicks(5);
		check(context.computeOnClient(client -> EmotePlayer.playing(FRIEND)) == Emotes.DEFAULT_DANCE, "walking and jumping don't stop an emote");
		context.runOnClient(client -> client.level.getPlayerByUUID(FRIEND).setPose(net.minecraft.world.entity.Pose.CROUCHING));
		context.waitTicks(3);
		check(context.computeOnClient(client -> EmotePlayer.playing(FRIEND)) == null, "sneaking stops an emote");
		context.runOnClient(client -> {
			Entity friend = client.level.getPlayerByUUID(FRIEND);
			friend.setPose(net.minecraft.world.entity.Pose.STANDING);
			friend.setPos(friend.getX() - 1.5, friend.getY() - 0.6, friend.getZ());
		});
		context.waitTicks(10);
	}

	/** The wolf trots on four legs and stands up for emotes; its tails, glow and particles show. The queen aims her rifle where she looks. */
	private static void checkFourLegsAndRifle(ClientGameTestContext context, TestSingleplayerContext world) {
		setChoice(context, Choice.character("Black Wolf"));
		context.runOnClient(client -> turnFriend(client, 80.0F));
		context.waitTicks(4);
		float[] trot = context.computeOnClient(client -> {
			net.minecraft.client.renderer.entity.state.AvatarRenderState avatar = (net.minecraft.client.renderer.entity.state.AvatarRenderState) friendRenderState(client);
			net.minecraft.client.model.player.PlayerModel model = friendModel(client);
			avatar.walkAnimationPos = 0.4F;
			avatar.walkAnimationSpeed = 1.0F;
			model.setupAnim(avatar);
			return new float[] {model.rightArm.xRot, model.leftLeg.xRot, model.leftArm.xRot, model.rightLeg.xRot};
		});
		check(Math.abs(trot[0] - trot[1]) < 0.01F && Math.abs(trot[2] - trot[3]) < 0.01F && Math.abs(trot[0]) > 0.3F,
			"the wolf trots: each front leg steps with the opposite back leg (" + trot[0] + ", " + trot[1] + ")");
		int particles = context.computeOnClient(client -> CharacterParticles.spawnedCount());
		context.waitTicks(20);
		check(context.computeOnClient(client -> CharacterParticles.spawnedCount()) > particles + 5, "blue flames come off the wolf's tails");
		context.takeScreenshot("90-friend-black-wolf-side");
		context.runOnClient(client -> EmotePlayer.start(client.level.getPlayerByUUID(FRIEND), Emotes.DEFAULT_DANCE));
		context.waitTicks(12);
		float rear = context.computeOnClient(client -> {
			net.minecraft.client.renderer.entity.state.AvatarRenderState avatar = (net.minecraft.client.renderer.entity.state.AvatarRenderState) friendRenderState(client);
			net.minecraft.client.model.player.PlayerModel model = friendModel(client);
			model.setupAnim(avatar);
			return model.body.xRot;
		});
		check(rear < -1.0F, "for emotes the wolf stands up on its back legs (" + rear + ")");
		context.runOnClient(client -> {
			turnFriend(client, 30.0F);
			client.particleEngine.clearParticles(); // flames left where the tails were before turning
			client.options.fov().set(55); // standing up, the wolf is taller than the picture
		});
		context.waitTicks(5);
		context.takeScreenshot("91-friend-black-wolf-default-dance");
		context.runOnClient(client -> {
			EmotePlayer.stop(FRIEND);
			client.options.fov().set(40);
		});
		context.waitTicks(8);
		world.getServer().runCommand("time set midnight");
		context.waitTicks(20);
		context.takeScreenshot("92-friend-black-wolf-at-night");
		world.getServer().runCommand("time set noon");
		context.waitTicks(10);

		setChoice(context, Choice.character("White Queen"));
		context.runOnClient(client -> client.particleEngine.clearParticles()); // the wolf's last flames
		float aim = context.computeOnClient(client -> {
			net.minecraft.client.renderer.entity.state.AvatarRenderState avatar = (net.minecraft.client.renderer.entity.state.AvatarRenderState) friendRenderState(client);
			net.minecraft.client.model.player.PlayerModel model = friendModel(client);
			avatar.xRot = 0.0F;
			avatar.yRot = 0.0F;
			model.setupAnim(avatar);
			return model.rightArm.xRot;
		});
		check(Math.abs(aim + (float) Math.PI / 2) < 0.06F, "the queen aims her rifle straight ahead (" + aim + ")");
		context.runOnClient(client -> turnFriend(client, 50.0F));
		context.waitTicks(3);
		context.takeScreenshot("93-friend-white-queen-aiming");
		context.runOnClient(client -> turnFriend(client, 0.0F));
		context.waitTicks(2);
	}

	/** An .ogg file named after an emote in the music folder plays instead of the note block tune. */
	private static void checkOwnMusic(ClientGameTestContext context) {
		Path folder = context.computeOnClient(client -> com.playercharacters.emote.EmoteMusic.folder());
		check(Files.isRegularFile(folder.resolve("README.txt")) && readString(folder.resolve("README.txt")).contains("Default Dance.ogg"),
			"the music folder explains itself");
		context.runOnClient(client -> {
			try (InputStream in = Files.newInputStream(FabricLoader.getInstance().getModContainer("playercharacters").orElseThrow()
				.findPath("assets/playercharacters/sounds/fart1.ogg").orElseThrow())) {
				byte[] ogg = in.readAllBytes();
				Files.write(folder.resolve("Default Dance.ogg"), ogg);
			} catch (IOException e) {
				throw new AssertionError(e);
			}
			com.playercharacters.emote.EmoteMusic.rescan();
		});
		setChoice(context, Choice.character("Penguin"));
		int started = context.computeOnClient(client -> com.playercharacters.emote.EmoteMusic.startedCount());
		int opened = context.computeOnClient(client -> com.playercharacters.emote.EmoteMusic.openedCount());
		int notes = context.computeOnClient(client -> EmotePlayer.notesPlayed());
		context.runOnClient(client -> EmotePlayer.start(client.level.getPlayerByUUID(FRIEND), Emotes.DEFAULT_DANCE));
		context.waitTicks(3);
		check(context.computeOnClient(client -> EmotePlayer.lastMusicResult()) == net.minecraft.client.sounds.SoundEngine.PlayResult.STARTED,
			"the sound engine started the music file, got " + context.computeOnClient(client -> EmotePlayer.lastMusicResult()));
		context.waitFor(client -> com.playercharacters.emote.EmoteMusic.openedCount() > opened, 100);
		context.waitTicks(20);
		check(context.computeOnClient(client -> com.playercharacters.emote.EmoteMusic.startedCount()) == started + 1,
			"the Default Dance played \"Default Dance.ogg\" from the music folder");
		check(context.computeOnClient(client -> EmotePlayer.notesPlayed()) == notes, "and not its note block tune");
		context.runOnClient(client -> EmotePlayer.stop(FRIEND));
		context.waitTicks(8);
		check(!context.computeOnClient(client -> EmotePlayer.playsOwnMusic(FRIEND)), "the music stops with the emote");
		context.runOnClient(client -> {
			try {
				Files.delete(folder.resolve("Default Dance.ogg"));
			} catch (IOException e) {
				throw new AssertionError(e);
			}
			com.playercharacters.emote.EmoteMusic.rescan();
		});
	}

	private static net.minecraft.client.model.player.PlayerModel friendModel(Minecraft client) {
		return ((net.minecraft.client.renderer.entity.player.AvatarRenderer<?>) client.getEntityRenderDispatcher().getRenderer(client.level.getPlayerByUUID(FRIEND)))
			.getModel();
	}

	/** The examples: eleven 3D characters installed into the clean game directory. */
	private static void checkExamples(ClientGameTestContext context) {
		List<String> ids = context.computeOnClient(client -> CharacterLibrary.all().stream().map(PlayerCharacter::id).toList());
		check(CharacterSettings.get().modelGraphics() == ModelGraphics.MEDIUM, "the fresh profile starts on Medium without opting into Ultra");
		// Sorted by name: Blue is called "67" now.
		check(ids.equals(List.of("Blue", "Alien", "Black Wolf", "Burger", "Frog", "Penguin", "Robot", "Skibidi Toilet", "Skinny Alien", "SpongeBob", "White Queen")),
			"example characters loaded, got " + ids);
		check(CharacterLibrary.get("Blue").displayName().equals("67"), "Blue is called 67, got " + CharacterLibrary.get("Blue").displayName());
		check(CharacterLibrary.get("Blue").model().jawOpenRadians() < 0.0F, "the top of the 7 lifts up when 67 talks");
		check(CharacterLibrary.get("Penguin").model().extras().smoke() != null, "the penguin has a cigarette to smoke");
		for (String id : MODELS) {
			PlayerCharacter character = CharacterLibrary.get(id);
			check(character.isModel() && character.model().quadCount() > 5000 && character.icon() != null,
				id + " is a 3D model with an icon (" + character.model().quadCount() + " polygons)");
			check(character.model().butt().y() > 0.2F && character.model().butt().z() < 0.0F,
				id + "'s butt is behind it, above the ground: " + character.model().butt());
			CharacterModel.Extras extras = character.model().extras();
			check(!extras.madParts().isEmpty() && (extras.fingerGesture() || extras.middleFinger() != null && extras.middleFinger().vertexCount() > 0),
				id + " has an angry face " + extras.madParts().keySet() + " and a middle finger");
			CharacterModel.ArmRig right = extras.rightRig();
			CharacterModel.ArmRig left = extras.leftRig();
			int expected = switch (id) {
				case "Penguin" -> 3;
				case "Skinny Alien", "Blue", "Black Wolf", "White Queen" -> 5;
				default -> 4;
			};
			int rightCount = id.equals("White Queen") ? 0 : expected; // her closed grip is part of the right arm mesh
			check(right != null && left != null && left.fingers().size() == expected && right.fingers().size() == rightCount
				&& right.elbow().distance(right.shoulder()) > 0.1F && List.of(left, right).stream().flatMap(rig -> rig.fingers().stream())
					.allMatch(finger -> finger.firstPerson() != null && finger.firstPerson().vertexCount() > 0),
				id + " has elbows and articulated first-person fingers (left " + expected + ", right " + rightCount + ")");
			check(!extras.blinkParts().isEmpty() && extras.bounce() > 0.0F, id + " blinks " + extras.blinkParts().keySet() + " and bobs as it walks");
			check(extras.firstPerson().rightArm() != null && extras.firstPerson().rightArm().vertexCount() >= character.model().part(CharacterModel.Bone.RIGHT_ARM)
				.vertexCount(), id + " has a detailed arm for first person (" + extras.firstPerson().rightArm().vertexCount() / 4 + " polygons)");
			checkDetailTiers(id, character.model());
		}
		CharacterModel toilet = CharacterLibrary.get("Skibidi Toilet").model();
		for (var bone : List.of(CharacterModel.Bone.RIGHT_ARM, CharacterModel.Bone.LEFT_ARM)) {
			var rig = toilet.extras().rig(bone);
			var fp = bone == CharacterModel.Bone.RIGHT_ARM ? toilet.extras().firstPerson().rightArm() : toilet.extras().firstPerson().leftArm();
			check(fp != null && fp.vertexCount() > toilet.part(bone).vertexCount() && fp.hand() != null && fp.hand().equals(toilet.part(bone).hand())
				&& rig.finger(CharacterModel.FingerRole.RING) == null && rig.fingers().stream().allMatch(CharacterModel.Finger::rigid),
				"Skibidi Toilet " + bone + " has a detailed first-person grip at the held-item anchor and four rigid digits");
		}
		check(CharacterLibrary.get("Penguin").model().extras().waddleRadians() > 0.1F, "the penguin waddles");
		check(CharacterLibrary.get("SpongeBob").model().extras().headTurn() == 0.3F && CharacterLibrary.get("Blue").model().extras().headTurn() == 0.0F,
			"SpongeBob's sponge turns a little, Blue's block not at all");
		check(CharacterLibrary.get("Skinny Alien").model().height() > 2.1F, "the skinny alien is tall: " + CharacterLibrary.get("Skinny Alien").model().height());
		CharacterModel burger = CharacterLibrary.get("Burger").model();
		check(burger.jawOpenRadians() < 0.0F, "the burger's bun opens upward");
		CharacterModel.Part head = burger.part(CharacterModel.Bone.HEAD);
		check(head != null && head.vertexCount() == 0, "the burger has a head joint without polygons");
		CharacterModel wolf = CharacterLibrary.get("Black Wolf").model();
		check(wolf.extras().fourLegs() && wolf.extras().tails().size() == 3 && wolf.extras().hideHeldItems(),
			"the black wolf walks on four legs and has three tails");
		check(wolf.extras().glowParts().size() >= 3 && wolf.extras().tails().stream().allMatch(tail -> tail.glow() != null),
			"the black wolf's eyes, runes and tail flames glow " + wolf.extras().glowParts().keySet());
		check(wolf.extras().particles().size() >= 5, "the black wolf gives off particles (" + wolf.extras().particles().size() + " kinds)");
		// Version 7's wolf had over 55,000 polygons (all of them drawn every frame up close); now it has about half.
		check(wolf.quadCount() < 30000, "the black wolf is lighter to draw: " + wolf.quadCount() + " polygons");
		CharacterModel queen = CharacterLibrary.get("White Queen").model();
		check(queen.extras().arms() == CharacterModel.Arms.RIFLE && queen.extras().hideHeldItems() && queen.height() > 1.8F,
			"the white queen holds a rifle, " + queen.height() + " blocks tall");
		check(queen.extras().rightRig().held() != null && queen.extras().rightRig().heldGlow() != null && queen.extras().rightRig().heldFirstPerson() != null,
			"the queen's rifle is held in her hand, so it goes where her hand goes");
		check(CharacterLibrary.problems().isEmpty(), "no load problems, got " + CharacterLibrary.problems());
	}

	/** Distances passed by the renderer are squared; test the last point in each range and the very next point. */
	private static void checkDetailTiers(String id, CharacterModel full) {
		double d12 = 12 * 12, d28 = 28 * 28, d64 = 64 * 64;
		CharacterModel balanced = full.forDistance(0, ModelGraphics.MEDIUM);
		CharacterModel coarse = full.forDistance(0, ModelGraphics.LOW);
		CharacterModel distant = full.simplest();
		check(full.forFirstPerson(ModelGraphics.HIGH) == full && full.forDistance(d28, ModelGraphics.HIGH) == full
			&& full.forDistance(Math.nextUp(d28), ModelGraphics.HIGH) == balanced && full.forDistance(d64, ModelGraphics.HIGH) == balanced
			&& full.forDistance(Math.nextUp(d64), ModelGraphics.HIGH) == coarse, id + " High: original through 28, balanced through 64, then coarse");
		check(full.forFirstPerson(ModelGraphics.MEDIUM) == balanced && full.forDistance(d12, ModelGraphics.MEDIUM) == balanced
			&& full.forDistance(Math.nextUp(d12), ModelGraphics.MEDIUM) == coarse && full.forDistance(d28, ModelGraphics.MEDIUM) == coarse
			&& full.forDistance(Math.nextUp(d28), ModelGraphics.MEDIUM) == distant && full.forDistance(15 * 15) == coarse && full.forDistance(40 * 40) == distant,
			id + " Medium: balanced through 12, coarse through 28, then distant");
		check(full.forFirstPerson(ModelGraphics.LOW) == coarse && full.forDistance(d12, ModelGraphics.LOW) == coarse
			&& full.forDistance(Math.nextUp(d12), ModelGraphics.LOW) == distant, id + " Low: coarse through 12, then distant");
		int f = full.quadCount(), b = balanced.quadCount(), c = coarse.quadCount(), d = distant.quadCount();
		check(f > b && b > c && c < f * 0.85 && d < c * 0.8 && d > 300,
			id + " original/balanced/coarse/distant: " + f + "/" + b + "/" + c + "/" + d + " polygons");
		double d16 = 16 * 16, d48 = 48 * 48, d96 = 96 * 96;
		check(full.forDistance(Math.nextUp(d16), ModelGraphics.ULTRA) == full && full.forDistance(d48, ModelGraphics.ULTRA) == full
			&& full.forDistance(Math.nextUp(d48), ModelGraphics.ULTRA) == balanced && full.forDistance(d96, ModelGraphics.ULTRA) == balanced
			&& full.forDistance(Math.nextUp(d96), ModelGraphics.ULTRA) == coarse && full.ultraStatus() == UltraStatus.UNREQUESTED,
			id + " Ultra: beyond 16 original through 48, balanced through 96, then coarse; neither these bands nor the old tiers requested a mesh");
	}

	/** Let Fabric keep ticking and rendering, including while the worker validates stock bytes in the production jar. */
	private static void awaitUltra(ClientGameTestContext context, String id, CharacterModel root, UltraStatus expected) {
		try {
			context.waitFor(client -> root.ultraStatus() == UltraStatus.READY || root.ultraStatus() == UltraStatus.UNAVAILABLE, 400);
		} catch (AssertionError e) {
			throw new AssertionError(id + " Ultra still " + root.ultraStatus() + " after 400 ticks; expected " + expected, e);
		}
		check(root.ultraStatus() == expected, id + " Ultra finished " + root.ultraStatus() + " (expected " + expected + ")");
	}

	private static void checkNearWorld(ClientGameTestContext context, String id) {
		CharacterModel root = CharacterLibrary.get(id).model();
		for (ModelGraphics tier : List.of(ModelGraphics.MEDIUM, ModelGraphics.LOW, ModelGraphics.HIGH)) {
			context.runOnClient(client -> CharacterSettings.get().setModelGraphics(tier));
			checkWorldDraw(context, root.forDistance(0, tier), id + " near " + tier);
		}
		Vec3 near = context.computeOnClient(client -> client.level.getPlayerByUUID(FRIEND).position());
		if (id.equals("Alien")) {
			// In first person the camera is above the player's feet. Straddle the cutoff with a real world draw.
			context.runOnClient(client -> {
				var friend = client.level.getPlayerByUUID(FRIEND);
				friend.setPos(client.player.position().add(Vec3.directionFromRotation(0, client.player.getYRot()).scale(15.98)));
				double cameraSq = ((EntityRenderState) friendRenderState(client)).distanceToCameraSq;
				check(client.player.distanceToSqr(friend) < 16 * 16 && cameraSq > 16 * 16 && cameraSq < 48 * 48
					&& Math.abs(cameraSq - client.gameRenderer.getMainCamera().position().distanceToSqr(friend.position())) < 1e-6,
					"friend within 16 blocks of the player but outside the near camera band (camera distance " + Math.sqrt(cameraSq) + ")");
				CharacterSettings.get().setModelGraphics(ModelGraphics.ULTRA);
			});
			checkWorldDraw(context, root, id + " Ultra outside the camera cutoff");
		}
		int revision = context.computeOnClient(client -> {
			CharacterSettings.get().setModelGraphics(ModelGraphics.ULTRA);
			var friend = client.level.getPlayerByUUID(FRIEND);
			friend.setPos(near);
			double cameraSq = ((EntityRenderState) friendRenderState(client)).distanceToCameraSq;
			int cold = root.ultraRevision();
			check(cameraSq > 0 && cameraSq < 16 * 16 && root.ultraStatus() == UltraStatus.UNREQUESTED
				&& root.forDistance(cameraSq, ModelGraphics.ULTRA) == root, id + " first near Ultra request returns High without preloading");
			return cold;
		});
		awaitUltra(context, id, root, UltraStatus.READY);
		CharacterModel ultra = root.forDistance(16 * 16, ModelGraphics.ULTRA);
		check(root.ultraRevision() > revision && ultra == root.forDistance(0, ModelGraphics.ULTRA) && ultra == root.forFirstPerson(ModelGraphics.ULTRA)
			&& ultra != root && ultra.quadCount() > root.quadCount(), id + " ready Ultra through 16 inclusive: " + ultra.quadCount()
			+ " world polygons vs High " + root.quadCount() + "; first person reuses the same near mesh");
		check(sameRig(root, ultra), id + " Ultra keeps High's bones, jaw, hand anchors, articulated fingers, props, tails and emitters");
		checkWorldDraw(context, ultra, id + " near ULTRA");
		int ready = root.ultraRevision();
		context.runOnClient(client -> CharacterSettings.get().setModelGraphics(ModelGraphics.MEDIUM));
		check(root.ultraStatus() == UltraStatus.UNREQUESTED && root.ultraRevision() > ready && CharacterLibrary.get(id).model() == root,
			id + " downgrade releases Ultra without replacing its High root");
	}

	/** Only the quiet friend contributes model vertices here. A blinking frame adds exactly the closed eyelids. */
	private static void checkWorldDraw(ClientGameTestContext context, CharacterModel mesh, String label) {
		long[] before = context.computeOnClient(client -> new long[] {CharacterModelRenderer.submitCount(), CharacterModelRenderer.emittedVertices()});
		context.waitFor(client -> CharacterModelRenderer.submitCount() > before[0], 40);
		long[] after = context.computeOnClient(client -> new long[] {CharacterModelRenderer.submitCount(), CharacterModelRenderer.emittedVertices()});
		long draws = after[0] - before[0], vertices = after[1] - before[1];
		var e = mesh.extras();
		int blink = e.blinkParts().values().stream().mapToInt(CharacterModel.Part::vertexCount).sum();
		int idle = mesh.quadCount() * 4 - blink - e.madParts().values().stream().mapToInt(CharacterModel.Part::vertexCount).sum()
			- (e.middleFinger() == null ? 0 : e.middleFinger().vertexCount());
		long extra = vertices - draws * idle;
		check(draws > 0 && idle > 0 && extra >= 0 && extra <= draws * blink && (blink == 0 || extra % blink == 0),
			label + ": " + draws + " world draws emitted " + vertices + " vertices (" + idle + " per idle draw, +" + blink + " per blink)");
	}

	private static boolean sameAnchors(CharacterModel.Part a, CharacterModel.Part b) {
		return a == null || b == null ? a == b : a.pivot().equals(b.pivot()) && Objects.equals(a.hand(), b.hand())
			&& (a.vertexCount() == 0) == (b.vertexCount() == 0);
	}

	private static boolean sameRig(CharacterModel high, CharacterModel ultra) {
		var a = high.extras();
		var b = ultra.extras();
		if (!high.texture().equals(ultra.texture()) || high.height() != ultra.height() || high.jawOpenRadians() != ultra.jawOpenRadians()
			|| !high.hip().equals(ultra.hip()) || !high.butt().equals(ultra.butt()) || a.arms() != b.arms() || a.stance() != b.stance()
			|| a.hideHeldItems() != b.hideHeldItems() || !Objects.equals(a.smoke(), b.smoke()) || !a.particles().equals(b.particles())
			|| !a.glowParts().keySet().equals(b.glowParts().keySet()) || a.tails().size() != b.tails().size()
			|| !sameAnchors(a.middleFinger(), b.middleFinger()) || !sameAnchors(a.firstPerson().middleFinger(), b.firstPerson().middleFinger())) return false;
		for (var bone : CharacterModel.Bone.values()) {
			if (!sameAnchors(high.part(bone), ultra.part(bone))) return false;
		}
		for (int i = 0; i < a.tails().size(); i++) {
			var x = a.tails().get(i);
			var y = b.tails().get(i);
			if (!x.base().equals(y.base()) || !x.tip().equals(y.tip()) || x.length() != y.length() || x.index() != y.index()
				|| !sameAnchors(x.part(), y.part()) || !sameAnchors(x.glow(), y.glow())) return false;
		}
		for (var side : List.of(CharacterModel.Bone.RIGHT_ARM, CharacterModel.Bone.LEFT_ARM)) {
			var x = a.rig(side);
			var y = b.rig(side);
			if (x == null || y == null || !x.shoulder().equals(y.shoulder()) || !x.elbow().equals(y.elbow()) || !x.wrist().equals(y.wrist())
				|| !x.hinge().equals(y.hinge()) || x.blend() != y.blend() || x.fingers().size() != y.fingers().size()
				|| !sameAnchors(x.held(), y.held()) || !sameAnchors(x.heldGlow(), y.heldGlow()) || !sameAnchors(x.heldFirstPerson(), y.heldFirstPerson())) return false;
			var fp = side == CharacterModel.Bone.RIGHT_ARM ? a.firstPerson().rightArm() : a.firstPerson().leftArm();
			var near = side == CharacterModel.Bone.RIGHT_ARM ? b.firstPerson().rightArm() : b.firstPerson().leftArm();
			if (!sameAnchors(fp, near) || near.vertexCount() <= fp.vertexCount()) return false;
			for (var f : x.fingers()) {
				var g = y.finger(f.role());
				if (g == null || !f.base().equals(g.base()) || !f.axis().equals(g.axis()) || !f.bend().equals(g.bend()) || f.length() != g.length()
					|| f.rigid() != g.rigid() || !Arrays.equals(f.joints(), g.joints()) || !Arrays.equals(f.angles(), g.angles())
					|| !sameAnchors(f.part(), g.part()) || !sameAnchors(f.firstPerson(), g.firstPerson())) return false;
			}
		}
		return true;
	}

	/**
	 * Puts the characters folder back the way version 2 left it (skin Robot and Frog, the old alien), with one file
	 * changed by the "user", then reloads: unchanged old examples are replaced, changed ones are kept.
	 */
	private static void checkUpgradeFromVersion2(ClientGameTestContext context, Path v2jar) {
		Path folder = CharacterLibrary.folder();
		context.runOnClient(client -> {
			try (java.nio.file.FileSystem jar = java.nio.file.FileSystems.newFileSystem(v2jar)) {
				for (String example : List.of("Alien", "Robot", "Frog", "Burger")) {
					Path dir = folder.resolve(example);
					if (Files.isDirectory(dir)) {
						try (var files = Files.list(dir)) {
							for (Path file : files.toList()) {
								Files.delete(file);
							}
						}
						Files.delete(dir);
					}
				}
				Files.createDirectories(folder.resolve("Alien"));
				for (String file : List.of("Robot.png", "Robot_talking.png", "Frog.png", "Frog.json", "README.txt",
					"Alien/model.obj", "Alien/character.json", "Alien/icon.png")) {
					Files.copy(jar.getPath("assets/playercharacters/examples/" + file), folder.resolve(file), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
				}
				// The user changed the frog's settings, so the old frog must stay.
				Files.writeString(folder.resolve("Frog.json"), "{ \"name\": \"My Frog\" }");
				Files.writeString(folder.resolve(".examples"), "Robot\nFrog\nAlien\n");
			} catch (IOException e) {
				throw new AssertionError("Couldn't set up the version 2 folder", e);
			}
			CharacterLibrary.reload();
		});
		check(!Files.exists(folder.resolve("Robot.png")) && !Files.exists(folder.resolve("Robot_talking.png")), "upgrade: the old skin robot was removed");
		check(CharacterLibrary.get("Robot").isModel(), "upgrade: the robot is 3D now");
		check(readString(folder.resolve("Alien").resolve("character.json")).contains("\"butt\""), "upgrade: the alien of version 2 was updated");
		check(Files.exists(folder.resolve("Frog.png")) && readString(folder.resolve("Frog.json")).contains("My Frog"), "upgrade: the changed old frog was kept");
		check(CharacterLibrary.get("Frog").isModel() && CharacterLibrary.problems().stream().anyMatch(problem -> problem.startsWith("Frog.png: skipped")),
			"upgrade: the 3D frog is used and Frog.png is reported: " + CharacterLibrary.problems());
		check(readString(folder.resolve(".examples")).equals("Robot\nFrog\n" + V8_MARKER + "Skibidi Toilet\n"),
			"upgrade: the examples list was updated");
		check(readString(folder.resolve("README.txt")).contains("middle finger"), "upgrade: README.txt was updated");
		context.runOnClient(client -> {
			try {
				Files.delete(folder.resolve("Frog.png"));
				Files.delete(folder.resolve("Frog.json"));
			} catch (IOException e) {
				throw new AssertionError(e);
			}
			CharacterLibrary.reload();
		});
		check(CharacterLibrary.problems().isEmpty() && CharacterLibrary.all().size() == MODELS.size(), "upgrade: eleven 3D characters and no problems");
	}

	/** Puts the robot back the way version 3 left it, with an old examples list: it gets updated, and the new characters arrive. */
	private static void checkUpgradeFromVersion3(ClientGameTestContext context, Path v3jar) {
		Path folder = CharacterLibrary.folder();
		context.runOnClient(client -> {
			try (java.nio.file.FileSystem jar = java.nio.file.FileSystems.newFileSystem(v3jar)) {
				for (String file : List.of("Robot/model.obj", "Robot/character.json", "Robot/icon.png")) {
					Files.copy(jar.getPath("assets/playercharacters/examples/" + file), folder.resolve(file), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
				}
				for (String example : List.of("Penguin", "Blue")) {
					try (var files = Files.list(folder.resolve(example))) {
						for (Path file : files.toList()) {
							Files.delete(file);
						}
					}
					Files.delete(folder.resolve(example));
				}
				Files.writeString(folder.resolve(".examples"), "Robot\nFrog\nAlien\nRobot 3D\nFrog 3D\nBurger\nSpongeBob\nSkinny Alien\n");
			} catch (IOException e) {
				throw new AssertionError("Couldn't set up the version 3 folder", e);
			}
			CharacterLibrary.reload();
		});
		check(readString(folder.resolve("Robot").resolve("model.obj")).equals(bundled(context, "Robot/model.obj")), "upgrade: the robot of version 3 was updated");
		check(Files.isDirectory(folder.resolve("Penguin")) && Files.isDirectory(folder.resolve("Blue")), "upgrade: the new characters were added");
		check(CharacterLibrary.problems().isEmpty() && CharacterLibrary.all().size() == MODELS.size(), "upgrade from 3: eleven characters and no problems");
	}

	/**
	 * Puts all eight examples back the way version 4 left them, with the old penguin's settings changed by the "user":
	 * the old Blue, SpongeBob and skinny alien are updated, and the changed penguin settings are kept.
	 */
	private static void checkUpgradeFromVersion4(ClientGameTestContext context, Path v4jar) {
		Path folder = CharacterLibrary.folder();
		context.runOnClient(client -> {
			try (java.nio.file.FileSystem jar = java.nio.file.FileSystems.newFileSystem(v4jar)) {
				for (String example : List.of("Alien", "Robot", "Frog", "Burger", "Penguin", "SpongeBob", "Skinny Alien", "Blue")) {
					for (String file : List.of("model.obj", "character.json", "icon.png")) {
						Files.copy(jar.getPath("assets/playercharacters/examples/" + example + "/" + file), folder.resolve(example).resolve(file),
							java.nio.file.StandardCopyOption.REPLACE_EXISTING);
					}
				}
				Files.writeString(folder.resolve("Penguin").resolve("character.json"), readString(folder.resolve("Penguin").resolve("character.json"))
					.replace("\"name\": \"Penguin\"", "\"name\": \"Pingu\""));
			} catch (IOException e) {
				throw new AssertionError("Couldn't set up the version 4 folder", e);
			}
			CharacterLibrary.reload();
		});
		check(CharacterLibrary.get("Blue").displayName().equals("67") && readString(folder.resolve("Blue").resolve("model.obj")).contains("o jaw"),
			"upgrade: Blue of version 4 became 67");
		check(readString(folder.resolve("SpongeBob").resolve("model.obj")).equals(bundled(context, "SpongeBob/model.obj"))
			&& readString(folder.resolve("Skinny Alien").resolve("model.obj")).equals(bundled(context, "Skinny Alien/model.obj")),
			"upgrade: SpongeBob and the skinny alien of version 4 were updated");
		check(CharacterLibrary.get("Penguin").displayName().equals("Pingu") && CharacterLibrary.get("Penguin").model().extras().smoke() == null,
			"upgrade: the penguin with changed settings was kept as it was, model too");
		CharacterModel edited = CharacterLibrary.get("Penguin").model();
		context.runOnClient(client -> {
			CharacterSettings.get().setModelGraphics(ModelGraphics.ULTRA);
			check(edited.forFirstPerson(ModelGraphics.ULTRA) == edited, "edited Penguin initially falls back to its own High arm");
		});
		awaitUltra(context, "edited Penguin", edited, UltraStatus.UNAVAILABLE);
		check(edited.forDistance(0, ModelGraphics.ULTRA) == edited && edited.forFirstPerson(ModelGraphics.ULTRA) == edited && edited.ultraRevision() == 0,
			"a user-edited Penguin without a companion keeps its own High world and first-person geometry");
		context.runOnClient(client -> {
			CharacterSettings.get().setModelGraphics(ModelGraphics.MEDIUM);
			try (InputStream in = Files.newInputStream(FabricLoader.getInstance().getModContainer("playercharacters").orElseThrow()
				.findPath("assets/playercharacters/examples/Penguin/character.json").orElseThrow())) {
				Files.write(folder.resolve("Penguin").resolve("character.json"), in.readAllBytes());
			} catch (IOException e) {
				throw new AssertionError(e);
			}
			CharacterLibrary.reload();
		});
		check(CharacterLibrary.problems().isEmpty() && CharacterLibrary.all().size() == MODELS.size() && CharacterLibrary.get("Penguin").model().extras().smoke() != null
			&& readString(folder.resolve("Penguin").resolve("model.obj")).equals(bundled(context, "Penguin/model.obj")),
			"upgrade from 4: once the settings match again the penguin is updated too, and it smokes");
	}

	/** Puts all eight examples back the way version 5 left them: every one of them is updated. */
	private static void checkUpgradeFromVersion5(ClientGameTestContext context, Path v5jar) {
		Path folder = CharacterLibrary.folder();
		List<String> examples = List.of("Alien", "Robot", "Frog", "Burger", "Penguin", "SpongeBob", "Skinny Alien", "Blue");
		context.runOnClient(client -> {
			try (java.nio.file.FileSystem jar = java.nio.file.FileSystems.newFileSystem(v5jar)) {
				for (String example : examples) {
					for (String file : List.of("model.obj", "character.json", "icon.png")) {
						Files.copy(jar.getPath("assets/playercharacters/examples/" + example + "/" + file), folder.resolve(example).resolve(file),
							java.nio.file.StandardCopyOption.REPLACE_EXISTING);
					}
				}
			} catch (IOException e) {
				throw new AssertionError("Couldn't set up the version 5 folder", e);
			}
			CharacterLibrary.reload();
		});
		for (String example : examples) {
			check(readString(folder.resolve(example).resolve("model.obj")).equals(bundled(context, example + "/model.obj"))
				&& readString(folder.resolve(example).resolve("character.json")).equals(bundled(context, example + "/character.json")),
				"upgrade: " + example + " of version 5 was updated");
		}
		check(CharacterLibrary.problems().isEmpty() && CharacterLibrary.all().size() == MODELS.size(), "upgrade from 5: eleven characters and no problems");
	}

	/** Older examples update; a v9 profile keeps its original triplets and its chosen graphics and player settings. */
	private static void checkUpgradeFromOlder(ClientGameTestContext context, Path jarFile, int version) {
		Path folder = CharacterLibrary.folder();
		String originalSettings = readString(settingsFile());
		List<String> examples = new ArrayList<>(List.of("Alien", "Robot", "Frog", "Burger", "Penguin", "SpongeBob", "Skinny Alien", "Blue"));
		if (version >= 7) {
			examples.addAll(List.of("White Queen", "Black Wolf"));
		}
		if (version == 9) examples.add("Skibidi Toilet");
		context.runOnClient(client -> {
			try (java.nio.file.FileSystem jar = java.nio.file.FileSystems.newFileSystem(jarFile)) {
				if (version == 9) {
					Files.copy(jar.getPath("assets/playercharacters/examples/README.txt"), folder.resolve("README.txt"),
						java.nio.file.StandardCopyOption.REPLACE_EXISTING);
					Files.writeString(folder.resolve(".examples"), V8_MARKER + "Skibidi Toilet\n");
					String settings = """
						{"modelGraphics":"high","talkingMouths":false,"defaultCharacter":"character:Robot",
						 "players":{"%s":{"name":"Friend","character":"character:Frog"}}}
						""".formatted(FRIEND);
					Files.writeString(settingsFile(), settings);
				}
				if (version == 8) {
					// V8 shipped ten models and had never recorded the new installation key.
					Path toilet = folder.resolve("Skibidi Toilet");
					for (String file : MODEL_FILES) {
						Files.delete(toilet.resolve(file));
					}
					Files.delete(toilet);
					Files.writeString(folder.resolve(".examples"), V8_MARKER);
				}
				for (String example : examples) {
					for (String file : MODEL_FILES) {
						Files.copy(jar.getPath("assets/playercharacters/examples/" + example + "/" + file), folder.resolve(example).resolve(file),
							java.nio.file.StandardCopyOption.REPLACE_EXISTING);
					}
				}
			} catch (IOException e) {
				throw new AssertionError("Couldn't set up the version " + version + " folder", e);
			}
			CharacterLibrary.reload();
		});
		if (version == 9) {
			try (var jar = java.nio.file.FileSystems.newFileSystem(jarFile)) {
				for (String example : examples) {
					for (String file : MODEL_FILES) {
						check(Files.mismatch(folder.resolve(example).resolve(file), jar.getPath("assets/playercharacters/examples/" + example + "/" + file)) == -1,
							"upgrade from 9: installed " + example + "/" + file + " remains byte-identical to the shipped v9 jar");
					}
				}
			} catch (IOException e) {
				throw new AssertionError("Couldn't compare the v9 install", e);
			}
			context.runOnClient(client -> {
				CharacterSettings settings = CharacterSettings.get();
				settings.load();
				check(settings.modelGraphics() == ModelGraphics.HIGH && !settings.talkingMouths() && settings.defaultChoice().equals(Choice.character("Robot"))
					&& settings.choiceFor(FRIEND).equals(Choice.character("Frog")) && readString(folder.resolve(".examples")).equals(V8_MARKER + "Skibidi Toilet\n")
					&& readString(folder.resolve("README.txt")).equals(readString(bundledPath("README.txt"))),
					"upgrade from 9: updates the stock guide but keeps High, mouth preference, local choices and the original install marker");
				loadSettings(originalSettings);
			});
		}
		for (String example : examples) {
			check(matchesBundledModel(folder, example), "upgrade from " + version + ": " + example + " matches bundled model, settings and icon");
		}
		check(CharacterLibrary.problems().isEmpty() && CharacterLibrary.all().size() == MODELS.size(), "upgrade from " + version + ": eleven characters and no problems");
		if (version == 8) {
			String key = V8_MARKER + "Skibidi Toilet\n";
			Path icon = folder.resolve("Skibidi Toilet/icon.png");
			check(readString(folder.resolve(".examples")).equals(key) && matchesBundledModel(folder, "Skibidi Toilet"),
				"upgrade from 8: Skibidi Toilet model, settings and icon installed under one new key");
			context.runOnClient(client -> {
				try {
					Files.delete(icon); // a deliberate deletion after installation must be respected on the next reload
					CharacterLibrary.reload();
					check(!Files.exists(icon) && CharacterLibrary.get("Skibidi Toilet").icon() == null && readString(folder.resolve(".examples")).equals(key),
						"upgrade from 8: reload preserves a deleted Skibidi icon and does not append another key");
					Files.copy(bundledPath("Skibidi Toilet/icon.png"), icon); // subsequent tests reload the complete example
				} catch (IOException e) {
					throw new AssertionError("Couldn't exercise the installed Skibidi icon", e);
				}
			});
		}
	}

	private static Path bundledPath(String file) {
		return FabricLoader.getInstance().getModContainer("playercharacters").orElseThrow().findPath("assets/playercharacters/examples/" + file).orElseThrow();
	}

	private static boolean matchesBundledModel(Path folder, String id) {
		try {
			for (String file : MODEL_FILES) {
				if (Files.mismatch(folder.resolve(id).resolve(file), bundledPath(id + "/" + file)) != -1) {
					return false;
				}
			}
			return true;
		} catch (IOException e) {
			throw new AssertionError("Couldn't compare bundled " + id, e);
		}
	}

	/** An example file as the mod has it. */
	private static String bundled(ClientGameTestContext context, String file) {
		return context.computeOnClient(client -> readString(FabricLoader.getInstance().getModContainer("playercharacters").orElseThrow()
			.findPath("assets/playercharacters/examples/" + file).orElseThrow()));
	}

	/** A skin character made from Minecraft's own Steve skin, and what happens when a skin has a 3D character's name. */
	private static void addSkinCharacter(ClientGameTestContext context) {
		Path folder = CharacterLibrary.folder();
		context.runOnClient(client -> {
			try (InputStream in = client.getResourceManager().open(Identifier.withDefaultNamespace("textures/entity/player/wide/steve.png"))) {
				byte[] png = in.readAllBytes();
				Files.write(folder.resolve("Tester.png"), png);
				Files.write(folder.resolve("Robot.png"), png);
			} catch (IOException e) {
				throw new AssertionError("Couldn't write the test skins", e);
			}
			CharacterLibrary.reload();
		});
		check(CharacterLibrary.get("Tester") != null && !CharacterLibrary.get("Tester").isModel()
			&& !CharacterLibrary.get("Tester").customTalkingFrame(), "Tester.png is a skin character with the automatic mouth");
		check(CharacterLibrary.get("Robot").isModel(), "the 3D Robot wins over Robot.png");
		check(CharacterLibrary.problems().stream().anyMatch(problem -> problem.startsWith("Robot.png: skipped")),
			"Robot.png is reported: " + CharacterLibrary.problems());
		context.runOnClient(client -> {
			try {
				Files.delete(folder.resolve("Robot.png"));
			} catch (IOException e) {
				throw new AssertionError("Couldn't delete Robot.png", e);
			}
			CharacterLibrary.reload();
		});
		List<String> loaded = CharacterLibrary.all().stream().map(PlayerCharacter::id).toList();
		check(CharacterLibrary.problems().isEmpty() && loaded.equals(List.of("Blue", "Alien", "Black Wolf", "Burger", "Frog", "Penguin", "Robot",
			"Skibidi Toilet", "Skinny Alien", "SpongeBob", "Tester", "White Queen")), "twelve characters including Tester and no problems: " + loaded);
	}

	private static void checkFirstPersonTiers(ClientGameTestContext context, String id) {
		CharacterModel full = CharacterLibrary.get(id).model();
		HumanoidArm side = context.computeOnClient(client -> client.player.getMainArm());
		var drawn = new EnumMap<ModelGraphics, Integer>(ModelGraphics.class);
		// End on Medium for the following punch, gesture and screenshot, just like the default client.
		for (ModelGraphics tier : List.of(ModelGraphics.HIGH, ModelGraphics.ULTRA, ModelGraphics.LOW, ModelGraphics.MEDIUM)) {
			context.runOnClient(client -> CharacterSettings.get().setModelGraphics(tier));
			if (tier == ModelGraphics.ULTRA) {
				// No friend, screen or third-person self here: the real empty-hand draw must request the mesh.
				awaitUltra(context, id + " first person", full, UltraStatus.READY);
			}
			int before = context.computeOnClient(client -> FirstPersonHands.armsDrawn());
			context.waitFor(client -> FirstPersonHands.armsDrawn() > before, 40);
			var fp = (tier == ModelGraphics.HIGH ? full : full.forDistance(0, tier)).extras().firstPerson();
			int expected = (side == HumanoidArm.RIGHT ? fp.rightArm() : fp.leftArm()).vertexCount();
			int actual = context.computeOnClient(client -> FirstPersonHands.lastArmVertices());
			drawn.put(tier, actual);
			check(expected > 0 && actual == expected, id + " " + tier + " first-person " + side + " arm: drew " + actual + " vertices, expected " + expected);
		}
		check(drawn.get(ModelGraphics.LOW) < drawn.get(ModelGraphics.MEDIUM) && drawn.get(ModelGraphics.MEDIUM) < drawn.get(ModelGraphics.HIGH)
			&& drawn.get(ModelGraphics.HIGH) < drawn.get(ModelGraphics.ULTRA),
			id + " first-person vertices decrease from ready Ultra to authored High to Medium to Low: " + drawn);
	}

	/** Sample the production arm submission on the render thread: no tick or partial frame can land between samples. */
	private static int checkPunch(LocalPlayer player, String id) {
		HumanoidArm main = player.getMainArm();
		float old = player.oAttackAnim, current = player.attackAnim;
		try {
			player.oAttackAnim = player.attackAnim = 0.0F;
			float relaxed = sampleCurl(main);
			player.swing(InteractionHand.MAIN_HAND);
			player.oAttackAnim = player.attackAnim = 0.5F; // same endpoints: getAttackAnim(partialTick) is always the peak
			float fist = sampleCurl(main), other = sampleCurl(main.getOpposite());
			check(player.swinging && player.swingingArm == InteractionHand.MAIN_HAND && relaxed > 0 && relaxed < 0.4F && fist > 0.8F && other > 0 && other < 0.4F,
				id + " first-person punch: relaxed=" + relaxed + ", peak=" + fist + ", non-attacking hand=" + other);
			return FirstPersonHands.armsDrawn();
		} finally {
			player.oAttackAnim = old;
			player.attackAnim = current;
		}
	}

	private static float sampleCurl(HumanoidArm side) {
		SubmitNodeStorage nodes = new SubmitNodeStorage(); // don't queue duplicate arms in the live game frame
		int before = FirstPersonHands.armsDrawn();
		if (!FirstPersonHands.renderCharacterArm(new PoseStack(), nodes, LightTexture.FULL_BRIGHT, side)
			|| FirstPersonHands.armsDrawn() != before + 1 || nodes.getSubmitsPerOrder().isEmpty()) {
			throw new AssertionError("No first-person arm submitted for " + side);
		}
		return FirstPersonHands.lastHandPose().curl[2];
	}

	/** Picker choices belong to this client; old outfit messages are ordinary chat, not selection updates. */
	private static void checkLocalSelections(Minecraft client) {
		CharacterSettings settings = CharacterSettings.get();
		UUID self = client.player.getUUID();
		PlayerCharacter burger = CharacterLibrary.get("Burger"), alien = CharacterLibrary.get("Alien"), toilet = CharacterLibrary.get("Skibidi Toilet");
		check(CharacterResolver.characterFor(self) == burger && CharacterResolver.characterFor(FRIEND) == alien, "our Burger pick did not change our Alien pick for Friend");
		var friend = client.level.getPlayerByUUID(FRIEND);
		var announcement = Component.literal("is playing as Black Wolf");
		ClientReceiveMessageEvents.CHAT.invoker().onReceiveChatMessage(announcement, null, friend.getGameProfile(), ChatType.bind(ChatType.EMOTE_COMMAND, friend), Instant.now());
		var whisper = Component.literal("[Player Characters] Friend is playing as White Queen");
		boolean visible = ClientReceiveMessageEvents.ALLOW_CHAT.invoker().allowReceiveChatMessage(whisper, null, friend.getGameProfile(),
			ChatType.bind(ChatType.MSG_COMMAND_INCOMING, friend), Instant.now());
		check(visible && CharacterResolver.characterFor(FRIEND) == alien && friendRenderState(client).playercharacters$character() == alien,
			"legacy outfit messages leave the local Alien visible and do not hide the whisper");
		CharacterResolver.withPreview(FRIEND, toilet, 1.0F, () -> check(CharacterResolver.characterFor(FRIEND) == toilet
			&& CharacterResolver.characterFor(self) == burger, "a Skibidi preview affects only the player being previewed"));
		check(CharacterResolver.characterFor(FRIEND) == alien, "closing the preview restores the local Alien");
		settings.setDefaultChoice(Choice.character("Skibidi Toilet"));
		settings.setChoice(FRIEND, "Friend", Choice.DEFAULT);
		check(settings.choiceFor(FRIEND).equals(Choice.DEFAULT) && CharacterResolver.characterFor(FRIEND) == toilet && CharacterResolver.characterFor(self) == burger,
			"clearing a player override follows the local default without changing explicit picks");
		settings.setChoice(FRIEND, "Friend", Choice.OWN_SKIN);
		check(CharacterResolver.characterFor(FRIEND) == null, "explicit own skin overrides the local model default");
		settings.setDefaultChoice(Choice.OWN_SKIN);
		settings.setChoice(FRIEND, "Friend", Choice.character("Alien"));
	}

	/** Zero new frozen renders is a cache hit only if the wheel still submits every occupied slice. */
	private static void checkWarmSlices(ClientGameTestContext context, int drawnBefore, String message) {
		checkSliceDraws(context, drawnBefore, 0, message);
	}

	private static int checkSliceDraws(ClientGameTestContext context, int before, int expected, String message) {
		int[] counts = context.computeOnClient(client -> new int[] {((EmoteWheelScreen) client.screen).iconsShown(), EmoteIconRenderer.drawnCount()});
		int delta = counts[1] - before;
		check(counts[0] == 8 && delta == expected, message + " (" + counts[0] + " submitted, " + delta + " new frozen draws; expected " + expected + ")");
		return counts[1];
	}

	private static void checkUltraWheel(ClientGameTestContext context, String id) {
		CharacterModel root = CharacterLibrary.get(id).model();
		// No friend or third-person self. Hold an ordinary item so the empty-hand renderer cannot request Ultra
		// ahead of the wheel. All eight initial recipes thus see the cold revision, regardless of worker speed.
		int bare = context.computeOnClient(client -> {
			client.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
			return EmoteIconRenderer.drawnCount();
		});
		context.waitTicks(12);
		checkSliceDraws(context, bare, 8, "equipping an item invalidates exactly the eight visible pictures");
		int baseline = context.computeOnClient(client -> {
			check(client.options.getCameraType() == CameraType.FIRST_PERSON && root.ultraStatus() == UltraStatus.UNREQUESTED,
				id + " wheel begins with an unrequested mesh in first person");
			CharacterSettings.get().setModelGraphics(ModelGraphics.ULTRA);
			return EmoteIconRenderer.drawnCount();
		});
		awaitUltra(context, id + " wheel", root, UltraStatus.READY);
		context.waitFor(client -> EmoteIconRenderer.drawnCount() >= baseline + 16, 80);
		int ready = checkSliceDraws(context, baseline, 16, "wheel redrew eight on tier change, then exactly eight on Ultra readiness");
		context.waitTicks(10);
		checkWarmSlices(context, ready, "the animated Ultra hub does not invalidate warm slices");
		context.takeScreenshot("85-emote-wheel-black-wolf-ultra");
		context.runOnClient(client -> CharacterSettings.get().setModelGraphics(ModelGraphics.MEDIUM));
		context.waitTicks(10);
		checkSliceDraws(context, ready, 8, "returning to Medium replaces the eight Ultra pictures once");
		context.runOnClient(client -> client.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
	}

	private static CycleButton<?> graphicsButton(Minecraft client) {
		for (GuiEventListener child : client.screen.children()) {
			if (child instanceof CycleButton<?> button && button.getValue() instanceof ModelGraphics) {
				return button;
			}
		}
		throw new AssertionError("No graphics tier button in the character menu");
	}

	private static Path settingsFile() {
		return FabricLoader.getInstance().getConfigDir().resolve("playercharacters.json");
	}

	private static void loadSettings(String json) {
		try {
			Files.writeString(settingsFile(), json);
			CharacterSettings.get().load();
		} catch (IOException e) {
			throw new AssertionError("Couldn't round-trip playercharacters.json", e);
		}
	}

	private static void checkMenuTier(ClientGameTestContext context, ModelGraphics tier) {
		String id = tier.name().toLowerCase(Locale.ROOT);
		check(context.computeOnClient(client -> {
			CycleButton<?> button = graphicsButton(client);
			String label = id.substring(0, 1).toUpperCase(Locale.ROOT) + id.substring(1);
			return button.getValue() == tier && CharacterSettings.get().modelGraphics() == tier && button.getMessage().getString().endsWith(": " + label);
		}) && JsonParser.parseString(readString(settingsFile())).getAsJsonObject().get("modelGraphics").getAsString().equals(id),
			"graphics menu shows " + tier + ", renderer setting agrees and JSON contains " + id);
	}

	private static void checkGraphicsMenu(ClientGameTestContext context) {
		checkMenuTier(context, ModelGraphics.MEDIUM);
		clickWidget(context, PlayerCharactersClientGameTest::graphicsButton);
		checkMenuTier(context, ModelGraphics.HIGH);
		String savedHigh = readString(settingsFile());
		context.takeScreenshot("52a-menu-graphics-high");
		clickWidget(context, PlayerCharactersClientGameTest::graphicsButton);
		checkMenuTier(context, ModelGraphics.ULTRA);
		String savedUltra = readString(settingsFile());
		clickWidget(context, PlayerCharactersClientGameTest::graphicsButton);
		checkMenuTier(context, ModelGraphics.LOW);
		String savedLow = readString(settingsFile());
		clickWidget(context, PlayerCharactersClientGameTest::graphicsButton);
		checkMenuTier(context, ModelGraphics.MEDIUM);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitFor(client -> client.screen == null, 40);
		context.runOnClient(client -> {
			loadSettings(savedLow);
			check(CharacterSettings.get().modelGraphics() == ModelGraphics.LOW, "Low saved by the menu reloads over live Medium");
			JsonObject legacy = JsonParser.parseString(savedLow).getAsJsonObject();
			legacy.remove("modelGraphics");
			legacy.addProperty("othersPicks", true);
			loadSettings(legacy.toString());
			check(CharacterSettings.get().modelGraphics() == ModelGraphics.MEDIUM && CharacterResolver.characterFor(FRIEND) == CharacterLibrary.get("Alien")
				&& CharacterResolver.characterFor(client.player.getUUID()) == CharacterLibrary.get("Burger"), "v8 config defaults to Medium and keeps both local picks");
			loadSettings(savedHigh);
			check(CharacterSettings.get().modelGraphics() == ModelGraphics.HIGH, "High saved by the menu reloads from disk over live Medium");
			legacy.addProperty("modelGraphics", "unknown-tier");
			loadSettings(legacy.toString());
			check(CharacterSettings.get().modelGraphics() == ModelGraphics.MEDIUM && CharacterResolver.characterFor(FRIEND) == CharacterLibrary.get("Alien")
				&& CharacterResolver.characterFor(client.player.getUUID()) == CharacterLibrary.get("Burger"), "unknown graphics falls back to Medium and keeps both local picks");
			loadSettings(savedUltra);
		});
		context.getInput().pressKey(InputConstants.KEY_K);
		context.waitForScreen(CharacterMenuScreen.class);
		checkMenuTier(context, ModelGraphics.ULTRA);
		context.takeScreenshot("52c-menu-reopened-ultra");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitFor(client -> client.screen == null, 40);
		context.runOnClient(client -> loadSettings(savedLow));
		context.getInput().pressKey(InputConstants.KEY_K);
		context.waitForScreen(CharacterMenuScreen.class);
		checkMenuTier(context, ModelGraphics.LOW);
		context.takeScreenshot("52b-menu-reopened-low");
		clickWidget(context, PlayerCharactersClientGameTest::graphicsButton);
		checkMenuTier(context, ModelGraphics.MEDIUM);
	}

	private static void setChoice(ClientGameTestContext context, Choice choice) {
		context.runOnClient(client -> CharacterSettings.get().setChoice(FRIEND, "Friend", choice));
		context.waitTicks(3);
	}

	private static void spawnFriend(Minecraft client) {
		LocalPlayer self = client.player;
		RemotePlayer friend = new RemotePlayer(client.level, new GameProfile(FRIEND, "Friend"));
		Vec3 forward = Vec3.directionFromRotation(0.0F, self.getYRot());
		float facingUs = self.getYRot() + 180.0F;
		friend.snapTo(self.getX() + forward.x * 3.2, self.getY(), self.getZ() + forward.z * 3.2, facingUs, 0.0F);
		friend.setYHeadRot(facingUs);
		friend.setYBodyRot(facingUs);
		friend.yHeadRotO = facingUs;
		friend.yBodyRotO = facingUs;
		friend.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
		friend.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
		friend.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
		friend.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
		friend.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
		client.level.addEntity(friend);
		self.setXRot(0.0F);
	}

	/** Turns the friend away from facing us by {@code degrees}. */
	private static void turnFriend(Minecraft client, float degrees) {
		Entity friend = client.level.getPlayerByUUID(FRIEND);
		float yaw = client.player.getYRot() + 180.0F + degrees;
		friend.setYRot(yaw);
		friend.yRotO = yaw;
		friend.setYHeadRot(yaw);
		friend.setYBodyRot(yaw);
		if (friend instanceof RemotePlayer remote) {
			remote.yHeadRotO = yaw;
			remote.yBodyRotO = yaw;
		}
	}

	private static CharacterRenderState friendRenderState(Minecraft client) {
		Entity friend = client.level.getPlayerByUUID(FRIEND);
		EntityRenderState state = client.getEntityRenderDispatcher().getRenderer(friend).createRenderState(friend, 1.0F);
		return (CharacterRenderState) state;
	}

	/** Checks what the player renderer is told to draw for the friend this frame. */
	private static void checkRenderState(ClientGameTestContext context, String character, boolean jawOpen) {
		float[] jaw = new float[1];
		String drawn = context.computeOnClient(client -> {
			CharacterRenderState state = friendRenderState(client);
			jaw[0] = state.playercharacters$jaw();
			PlayerCharacter drawnCharacter = state.playercharacters$character();
			return drawnCharacter == null ? null : drawnCharacter.id();
		});
		check(character.equals(drawn), "friend is drawn as " + drawn);
		check(jawOpen ? jaw[0] > 0.4F : jaw[0] < 0.05F, "jaw is " + (jawOpen ? "open" : "closed") + " (" + String.format("%.2f", jaw[0]) + ")");
	}

	private static float fartBend(ClientGameTestContext context) {
		return context.computeOnClient(client -> friendRenderState(client).playercharacters$fart());
	}

	private static void checkSkin(ClientGameTestContext context, UUID player, String suffix) {
		PlayerSkin skin = context.computeOnClient(client -> client.level.getPlayerByUUID(player) instanceof AbstractClientPlayer p ? p.getSkin() : null);
		check(skin != null && skin.body().texturePath().getPath().endsWith(suffix),
			"rendered skin is the " + suffix.substring(1) + " frame (" + (skin == null ? null : skin.body().texturePath()) + ")");
	}

	private record Area(int x, int y, int width, int height) {
	}

	private interface AreaFinder {
		Object find(Minecraft client);
	}

	/** Moves the mouse to the middle of a widget (or area) and left-clicks it. */
	private static void clickWidget(ClientGameTestContext context, AreaFinder finder) {
		double[] position = context.computeOnClient(client -> {
			Object found = finder.find(client);
			Area area = found instanceof AbstractWidget widget
				? new Area(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight())
				: (Area) found;
			var window = client.getWindow();
			return new double[] {(area.x() + area.width() / 2.0) * window.getScreenWidth() / window.getGuiScaledWidth(),
				(area.y() + area.height() / 2.0) * window.getScreenHeight() / window.getGuiScaledHeight()};
		});
		context.getInput().setCursorPos(position[0], position[1]);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTick();
	}

	@SuppressWarnings("unchecked")
	private static <T> T find(List<? extends GuiEventListener> children, Class<T> type) {
		for (GuiEventListener child : children) {
			if (type.isInstance(child)) {
				return (T) child;
			}
		}
		throw new AssertionError("No " + type.getSimpleName() + " on screen");
	}

	static String readString(Path file) {
		try {
			return Files.readString(file);
		} catch (Exception e) {
			throw new AssertionError("Couldn't read " + file, e);
		}
	}

	static void check(boolean condition, String what) {
		if (!condition) {
			throw new AssertionError("Check failed: " + what);
		}
		System.out.println("[playercharacters-test] OK: " + what);
	}

	/** Feeds loud 20 ms voice frames for a player from a background thread, like Simple Voice Chat does. */
	private static final class Talking implements AutoCloseable {
		private final AtomicBoolean running = new AtomicBoolean(true);
		private final Thread thread;

		private Talking(UUID player) {
			short[] frame = new short[960];
			for (int i = 0; i < frame.length; i++) {
				frame[i] = (short) (6000 * Math.sin(2 * Math.PI * 220 * i / 48000.0));
			}
			this.thread = new Thread(() -> {
				while (this.running.get()) {
					TalkTracker.onAudioFrame(player, frame);
					try {
						Thread.sleep(20);
					} catch (InterruptedException e) {
						return;
					}
				}
				TalkTracker.onAudioFrame(player, new short[0]);
			}, "fake-voice-" + player);
			this.thread.setDaemon(true);
			this.thread.start();
		}

		static Talking start(UUID player) {
			return new Talking(player);
		}

		@Override
		public void close() {
			this.running.set(false);
			try {
				this.thread.join(1000);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
	}
}
