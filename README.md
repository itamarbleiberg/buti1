# Player Characters v10.0.0

**Fabric · Minecraft 1.21.11** — [Download v10.0.0 (.jar)](https://raw.githubusercontent.com/itamarbleiberg/buti1/download/player-characters-10.0.0.jar) · [Install](#install)

Choose how each player looks on your screen, including yourself. Use a skin or 3D model you made, or pick from
**11 bundled 3D characters**: Alien, Robot, Frog, Burger, Penguin, SpongeBob, Skinny Alien, 67, White Queen,
Black Wolf and Skibidi Toilet.

**New in v10:** Opt in with **K → Model graphics → Ultra** for authored close-up variants of all 11 characters,
including their first-person hands, and [extra motion for seven emotes](#ultra-emote-motion).
**Medium is still the default**; Low, Medium and High are unchanged.

- Mouths open while players talk in [Simple Voice Chat](https://modrinth.com/plugin/simple-voice-chat).
- Press **B** for the emote wheel: 32 emotes like the Default Dance, the 67, the Floss and the Griddy. You can walk,
  run and jump while you dance; sneaking stops the emote. You can give the dances your own music.
- Emotes use bent elbows and, on 3D characters, jointed fingers. [Hand placement](#elbows-and-fingers) accounts
  for short arms and wide bodies.
- Farting and the middle finger are on the wheel too, or type "fart", "fuck you" or "fuck off" in chat.
- Character choices stay on your client. You can [share an emote](#sharing-an-emote) you play from the wheel.
- In first person you see your character's own hand: relaxed fingers that move a little, a fist when you punch, your
  middle finger, and a green screen when you fart.
- The penguin's cigarette glows and smokes, and every few seconds it blows out a puff.

While a player is shown as a character, you don't see their armor, but you still see their name tag and (except for
the queen and the wolf) the item they're holding.

**High (left) vs. Ultra (right), captured in Minecraft 1.21.11.** The camera matches within each pair, and the
Ultra model is fully loaded. [Watch Robot's Wave on the same beat at both settings (animated WebP)](screenshots/v10-wave.webp).

![Six in-game comparisons: Robot's visor, Black Wolf's muzzle, Skibidi Toilet's repaired hairline, Robot's first-person hand, Wave and Hype](screenshots/v10-ultra-comparison.png)

| Skibidi Toilet waving with a pipe arm | Character menu (K) |
|---|---|
| ![Skibidi Toilet waving](screenshots/v9-skibidi-wave.png) | ![Character menu with Model graphics and Share emotes settings](screenshots/v9-character-menu.png) |

| Emote wheel (B): Skibidi Toilet | The same wheel as the Black Wolf |
|---|---|
| ![Wheel showing Skibidi Toilet in eight poses](screenshots/v9-wheel-skibidi-toilet.png) | ![Wheel showing Black Wolf in eight poses](screenshots/v9-wheel-black-wolf.png) |

| White Queen | Her rifle follows where she looks | Black Wolf | At night its eyes, runes and flames glow |
|---|---|---|---|
| ![White Queen](screenshots/white-queen-hype.png) | ![Queen aiming](screenshots/white-queen-aiming.png) | ![Black Wolf](screenshots/black-wolf.png) | ![Black Wolf at night](screenshots/black-wolf-night.png) |

| Walking while dancing | The wolf stands up to dance |
|---|---|
| ![Walking while dancing](screenshots/emote-walking.png) | ![Wolf dancing](screenshots/black-wolf-dance.png) |

| Default Dance | Griddy | 67 | Jumping Jacks |
|---|---|---|---|
| ![Default Dance](screenshots/emote-default-dance.png) | ![Griddy](screenshots/emote-griddy.png) | ![67](screenshots/emote-67.png) | ![Jumping Jacks](screenshots/emote-jumping-jacks.png) |

| First person: your own arm | The queen's arm and rifle | The wolf's paw | Your middle finger |
|---|---|---|---|
| ![Own arm](screenshots/first-person-arm.png) | ![Queen in first person](screenshots/first-person-queen.png) | ![Wolf in first person](screenshots/first-person-wolf.png) | ![First person middle finger](screenshots/first-person-finger.png) |

| Penguin (its middle feather) | Alien | Skinny Alien | 67 |
|---|---|---|---|
| ![Penguin](screenshots/finger-penguin.png) | ![Alien](screenshots/finger-alien.png) | ![Skinny Alien](screenshots/finger-skinny-alien.png) | ![67](screenshots/finger-67.png) |

These four are saying "fuck you" with their own fingers.

| Elbows on a normal skin (Flex) | Hands make a heart | The penguin's smoke and puffs |
|---|---|---|
| ![Normal skin flexing](screenshots/elbows-steve-flex.png) | ![67 heart](screenshots/emote-heart.png) | ![Penguin smoking](screenshots/penguin-smoking.png) |

| Robot talking | Frog talking | Burger talking (its top bun is the mouth) |
|---|---|---|
| ![Robot](screenshots/robot-talking.png) | ![Frog](screenshots/frog-talking.png) | ![Burger](screenshots/burger-talking.png) |

| Farting | | | In first person your screen turns green |
|---|---|---|---|
| ![Burger fart](screenshots/fart-burger.png) | ![Robot fart](screenshots/fart-robot.png) | ![Alien fart](screenshots/fart-alien.png) | ![Fart screen](screenshots/first-person-fart.png) |

| Middle finger with a normal skin | Robot | Burger |
|---|---|---|
| ![Steve](screenshots/finger-steve.png) | ![Robot](screenshots/finger-robot.png) | ![Burger](screenshots/finger-burger.png) |

| Alien from the side, holding a sword | Normal player in armor | Same player as a skin character (armor hidden) |
|---|---|---|
| ![Alien side](screenshots/alien-side.png) | ![Armor](screenshots/armor-normal.png) | ![Armor hidden](screenshots/armor-hidden.png) |

| Choosing a character | Key binds |
|---|---|
| ![Character picker](screenshots/picker.png) | ![Key binds](screenshots/key-binds.png) |

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/) 0.20.1 or newer for Minecraft 1.21.11.
2. Remove any older `player-characters-*.jar` from `.minecraft/mods`, then put these files there:
   - [Download `player-characters-10.0.0.jar`](https://raw.githubusercontent.com/itamarbleiberg/buti1/download/player-characters-10.0.0.jar)
   - [Fabric API](https://modrinth.com/mod/fabric-api) for 1.21.11
   - Optional: [Simple Voice Chat](https://modrinth.com/plugin/simple-voice-chat) for Fabric 1.21.11. Talking mouths
     need Simple Voice Chat on both your client and the server.

Player Characters runs on your client; the server and other players don't need to install it. Players without the
mod see normal Minecraft appearances. A [shared emote](#sharing-an-emote) appears to them as ordinary chat.

## Use

| Key (default) | What it does |
|---|---|
| **K** | Open the character menu |
| **U** | Turn talking mouths on/off |
| **B** | Open the emote wheel |

Change the keys in **Options > Controls > Key Binds > Player Characters**.

In the character menu:

- Every player on the server is listed (you are first). Click the button next to a player to preview and choose
  their appearance. This changes only your view, even when you choose a character for yourself.
- **Default** decides what everyone you haven't picked for looks like: their own skin, a random character
  (each player always gets the same one), or one specific character.
- **Model graphics** cycles through Low, Medium, High and Ultra. This setting only affects your view; see the
  [distance thresholds](#model-graphics).
- **Talking mouths** does the same as the U key.
- **Farts** and **Middle finger** turn those emotes on or off, for everyone you see.
- **Emote music** turns the dances' music on or off (its volume is "Jukebox/Note Blocks" in the sound settings).
- **Share emotes** controls whether playing an emote from the wheel sends it to chat. Turn it off to keep your
  wheel emotes local.
- **Characters folder** opens the folder with your characters, **Music folder** the one for your own emote music.
  **Reload** loads new or changed files.

Your choices are saved in `.minecraft/config/playercharacters.json`.

### Model graphics

Read each row from near to far. Distances are in blocks from the camera; “through” includes the endpoint.
Original means the model you see up close on High.

| Setting | Mesh by camera distance |
|---|---|
| Low | Coarse through 12 → Distant beyond 12 |
| **Medium (default)** | Balanced through 12 → Coarse through 28 → Distant beyond 28 |
| High | Original through 28 → Balanced through 64 → Coarse beyond 64 |
| **Ultra (opt-in)** | Authored near mesh through 16 → Original through 48 → Balanced through 96 → Coarse beyond 96 |

The first close-up on Ultra requests just that character's near mesh in the background. You see the original High
mesh while it loads, or if no valid Ultra version is available. First-person hands and the character picker use
the close-up mesh for your setting; the [emote wheel](#emote-wheel) uses its own preview distances.

Ultra draws more polygons, uses more memory and can lower FPS. Its cache holds at most **24 ready Ultra meshes**
and **96 MiB of newly packed vertex and color data** across them. This is not a cap on total heap use: base models,
temporary loading data and the rest of Minecraft are outside that budget. In one test with a nearby Robot on the
llvmpipe software renderer, writing vertices took about 1.6 ms per draw on High and 2.5 ms on ready Ultra. That
measures the vertex writer, not a whole frame or your game's FPS.

## Emote wheel

Press **B** (or hold it). The wheel shows 8 emotes at a time, on 4 pages. The eight slices are cached, frozen
portraits; only the highlighted emote in the center animates. The wheel chooses model detail using a simulated
distance rather than your camera's position:

| Model graphics | Slice distance | Center distance | Time between center pose samples |
|---|---:|---:|---:|
| Low | 20 blocks | 32 blocks | 125 ms |
| Medium | 20 blocks | 32 blocks | 80 ms |
| High | 20 blocks | 32 blocks | 50 ms |
| **Ultra only** | **5 blocks** | **5 blocks** | **25 ms** (up to 40 samples per second) |

If the Ultra mesh finishes loading while the wheel is open, the slices redraw in the same frozen poses. The
sample rate affects only the center preview, not the emote's speed or the game's FPS limit.

- Point the mouse at an emote, or scroll: scrolling past the last one of a page goes to the next page. The arrow keys,
  the number keys 1 to 8 and the **<** **>** buttons work too.
- Click (or press Enter) to play it. If you held B down while choosing, letting go of B plays it. Esc or a right click
  closes the wheel.

| Page 1 | Page 2 | Page 3 | Page 4 |
|---|---|---|---|
| Default Dance, 67, Floss, Wave, Dab, Griddy, Fart, Middle Finger | Clap, Salute, Facepalm, Laugh, Cry, Bow, Shrug, Think | Jumping Jacks, Spin, Chicken Dance, Robot, Disco, Air Guitar, Headbang, Hype | Flex, Push-Ups, Sit, Zombie, L Dance, Heart, Blow a Kiss, Cheer |

- **You can walk, run and jump during an emote.** The legs walk while the arms keep dancing, except in emotes that
  use the legs themselves (the Griddy, Sit and Push-Ups).
- **Sneaking stops the emote.** So do swimming, flying with an elytra, sleeping, riding, attacking and using an item.
- Dances repeat for up to a minute; the others play once.
- In first person the camera turns around to watch your character from the front. When you start walking it moves
  behind you, so you can see where you're going, and afterwards it goes back to first person. If you change the
  camera yourself (F5), it's left the way you set it.
- The Default Dance, the Floss, the Griddy and Hype follow the moves of the Fortnite emotes: the Default Dance steps with
  pumping fists, throws both arms up, slams them down, points and crosses its arms, and the Griddy taps its heels with
  its hands around its eyes like goggles.
- Dances play a short note block tune and music notes float up; some emotes have hearts, tears or sparkles.

Every emote works for 3D characters, skin characters and normal skins. The wolf stands up on its back legs for
emotes and uses its front legs as arms.

### Ultra emote motion

With Ultra selected, seven emotes have extra motion in the world and on the wheel. This changes the poses, not
playback speed, duration, audio or gameplay. The other 25 emotes keep their usual motion.

| Emote | What to look for on Ultra |
|---|---|
| Wave | The wrist trails the sweep and the outer fingers curl on the way back. |
| Default Dance | The fists close little finger first, thumb last, on the downward slam. |
| Hype | The chest leads each punch; the raised fist rolls as the other hand loosens. |
| Griddy | The elbows follow the arm swing and the fingers form rings for the goggles pose. |
| Air Guitar | The right hand picks while the left middle and ring fingers change frets. |
| Shrug | One palm turns up before the other, then the shoulders settle into the hold. |
| Think | The hand strokes the chin once, followed by an upward glance. |

### Elbows and fingers

Emotes bend the arms at the elbows: fists pump in the Default Dance, a forearm lifts to wave, and elbows bend as
the body goes down in push-ups. The forearm also turns, so palms face up in the 67 and the shrug.

Hand placement uses each model's arm length and the shape of its posed torso, head and moving jaw. A
facepalm aims for the face, not its center; the solver also checks the forearm and curled fingers to reduce
clipping along the way. A wide character with short arms can clap toward its front corners without its palms
meeting. The arms don't stretch to force contact, and some poses can still overlap.

- **3D characters** bend smoothly at the elbow (the arm's surface bends over a short stretch, so it doesn't tear), and
  their fingers curl at their joints. Emotes that need fingers use them: fists in the Default Dance, Hype and Flex,
  pointing in the Disco, rock horns in Headbang, an L on the forehead, curved hands for the heart. The others leave
  the hands relaxed. Holding an item closes the hand around it.
- **The middle finger** is made with the hand's own fingers: the forearm goes up beside the face, the back of the hand
  toward whoever is in front, and only the middle finger stays out. The penguin does it with the middle feather of its
  flipper. The queen and the wolf keep their own gesture (her right hand is on the rifle, and the wolf's toes are
  short), and so do characters you made with a `middle_finger` object.
- **Minecraft's own model** (normal skins and skin characters) has no elbows, so while an emote bends an arm, the mod
  draws that arm again bent in the middle. A player wearing a chestplate keeps straight arms, because the armor
  can't bend; the arm then points to where the hand would be, as before.

### Your own music

The mod can't include music from Fortnite or other games: those songs are copyrighted, and this repository is
public. Instead, any emote can play a music file you put in the **Music folder**
(`.minecraft/config/playercharacters/music/`):

- Name the file after the emote, like `Default Dance.ogg`, `Griddy.ogg` or `Floss.ogg` (the folder has a
  `README.txt` with all the names). It plays instead of that emote's note block tune, and dances repeat it.
- Only Ogg Vorbis (`.ogg`) works. Convert MP3 or WAV files first, for example with [Audacity](https://www.audacityteam.org/).
- New files are noticed within a few seconds. The volume is "Jukebox/Note Blocks" in the sound settings.
- The music plays for whoever you see doing that emote. Other players hear the files in their own music folder,
  not yours.

## Farts and the middle finger

- **Fart**: the character bends over, a green cloud puffs out of its butt and you hear a fart.
- **Middle finger**: the character holds up its hand at whoever is in front of it with the middle finger out (the
  3D characters with their own fingers, see [Elbows and fingers](#elbows-and-fingers)), puts away what it holds in
  that hand, and looks mad for about 3 seconds (angry eyebrows, and an angry cloud above its head). Players in a normal
  skin get a finger and eyebrows added to the Minecraft model.

Play them from the emote wheel, or type the words in chat: "fart" for a fart, "fuck you" or "fuck off" for the middle
finger. They aren't started by talking anymore (version 6 listened for the words in voice chat; version 7 removed that
and deletes the 47 MB speech model it had unpacked in `.minecraft/playercharacters/speech-model`).

In first person you see it too: your hand comes up in front of you, palm toward you, with only the middle finger out,
and when you fart your screen turns green while gas bubbles float up and pop.

## Your hand in first person

As a 3D character you see your character's own arm, drawn bigger than on the character and with more detail. Its
fingers are relaxed, each a little more curled than the one before, and they move a little all the time. When you
punch, the hand closes into a fist (the wolf's toes curl in). The queen holds her rifle.

## Sharing an emote

With **K → Share emotes** enabled, choosing **Wave** on the wheel while someone else is online plays the wave
locally and sends `/me waves` to public chat. Other clients with the mod show the wave on whichever skin or
character **they** chose for you. Everyone else just sees the chat line. The wheel sends at most one message
every two seconds.

Turn **Share emotes** off to play from the wheel without posting. The switch only controls what you send; it
doesn't mute other players' shared emotes. Joining a server, browsing the wheel or changing a character doesn't
send a message, and you don't need matching models.

## Characters

Characters live in `.minecraft/config/playercharacters/characters/`. On a fresh install the mod puts all 11
bundled models there (`67` uses the folder `Blue`) along with a `README.txt` for making your own.

- **Skibidi Toilet**: a grinning head turns above a porcelain bowl and tank, which stay facing forward. Its eyes
  blink, its jaw opens when talking, and the jointed grippers on its pipe arms can wave or hold an item. The
  [official Series One figure](https://skibiditoilet.shop/products/skibidi-toilet-mystery-collector-figure-series-one)
  was a visual reference for the silhouette only. The mesh and vertex colors were made for this mod; no product
  photo or external model is bundled.
- **Penguin**: its cigarette tip glows at night. Smoke follows it through dances, with a bigger puff every few
  seconds. Only the puffs show in first person, so the plume doesn't block your view.
- **White Queen**: a white chess queen with a face, a crown and pearls, holding a sniper rifle with a scope. Both
  arms aim the rifle wherever she looks, and in first person you see the rifle in your hand. She doesn't show held
  items, because her hands are on the rifle.
- **Black Wolf**: a big black wolf with thick fur, a mane, glowing blue eyes and runes, and three tails that sway and
  burn with blue soul flames. It walks and runs on four legs, leaves dark mist when it sprints, and stands up on its
  back legs for emotes.

Upgrading from v8 adds Skibidi Toilet once. Unchanged bundled examples can be updated; if you edited an example,
its files are kept together rather than mixing your edits with a new model. Deleted examples don't come back.
If a skin and a 3D folder have the same name, the 3D one is used and the menu tells you which file was skipped.

### 3D characters

A folder with a `model.obj`, like `Alien/`:

- `model.obj` (required): a Wavefront OBJ model, the format Blender and most 3D model sites can export.
  Use Y up, facing forward (+Z), 1 unit = 1 block. Split the model into objects named `head`, `jaw`, `body`,
  `right_arm`, `left_arm`, `right_leg` and `left_leg`. Each part moves like the same part of a normal player
  (walking, looking around, swinging, sneaking), and the `jaw` opens while the player talks.
  Objects with other names move with the body.
- Optional objects:
  - `mad_head` (or `mad_jaw`, `mad_body`...) is only drawn while the character is mad, `calm_head` and so on only
    while it isn't, and `middle_finger` is a right arm making the gesture, used instead of `right_arm`. Model it
    hanging down like `right_arm`, with the finger pointing forward: the emote raises the arm forward, which turns the
    finger up.
  - `blink_head` (or `blink_jaw`...) are closed eyelids: they show for a moment every few seconds.
  - `glow_head` (or `glow_body`...) glows in the dark, like the wolf's eyes and runes.
  - Objects whose names start with `tail` (`tail_left`, `tail_middle`...) sway by themselves, bending along their
    length: slowly while standing, faster while walking, and they wag during emotes. `glow_tail...` glows and sways
    with the tail of the same name.
  - `fp_right_arm`, `fp_left_arm` and `fp_middle_finger` are more detailed arms, only drawn in first person.
  - Fingers that curl, new in version 8: `right_thumb`, `right_index`, `right_middle`, `right_ring` and
    `right_little` (or `right_pinky`), and the same with `left_`. Each is its own object that moves with the hand, and
    `fp_right_index` and so on are their first-person versions. A hand can have fewer (a cartoon glove has no ring
    finger).
  - `right_hand` (and `left_hand`) is something held in the hand that moves with it as a whole, like the queen's
    rifle; `glow_right_hand` glows. `fp_right_hand` is its first-person version.
- `ultra.obj` (optional): [close-up replacements](#custom-ultra-detail) for selected objects in `model.obj`.
- `texture.png` (optional): the texture. Without it, the model's vertex colors are used.
- `character.json` (optional): `name`, `height` (in blocks), `size` (scale), `turn` (degrees, if the model faces
  the wrong way), `jaw_angle` (degrees; negative opens the jaw upward like a lid, as the Burger's bun does),
  `butt` (where the fart cloud comes out), `waddle` (degrees it rocks from side to side while walking),
  `head_turn` (0 to 1: how much of the player's looking around the head copies), `smoke` (where smoke rises from,
  moving with the head, like the tip of the penguin's cigarette), `bounce` (blocks the character bobs up and down with
  each step), and per-part `pivot` (the joint) and `hand` (where held items go). New in version 7:
  - `stance`: `"four_legs"` for animals. Then `right_arm`/`left_arm` are the front legs and `right_leg`/`left_leg`
    the back legs (`front_right_leg` and so on work as names too). They trot in diagonal pairs, and for emotes the
    character stands up on its back legs.
  - `arms`: `"rifle"` holds both arms out where the player looks, like aiming a rifle (model the rifle as part of
    `right_arm`, or as `right_hand`).
  - `hide_held_items`: `true` doesn't show the items the player holds.
  - New in version 8, for arms: `elbow` (the elbow joint) and `wrist` (where the forearm ends and its twist stops), like
    `"right_arm": { "pivot": [...], "hand": [...], "elbow": [-0.21, 1.07, 0.1], "wrist": [-0.23, 0.77, 0.15] }`.
    Without them the elbow is guessed halfway down the arm. The forearm bends toward the front.
  - For fingers: `pivot` (the knuckle), `tip`, and `curl` (which way the tip goes when the finger curls, toward the
    palm), like `"right_index": { "pivot": [...], "tip": [...], "curl": [1, 0, 0] }`. Optional: `joints` (where it bends,
    as fractions of its length from the knuckle, default `[0, 0.44, 0.74]`, or `[0, 0.5]` for a thumb), `angles`
    (degrees each joint bends in a fist) and `rigid` (`true` bends sharply at the joints, like the robot's grippers).
  - `particles`: a list of particles that keep coming out of the character, for example
    `{ "particle": "soul_fire_flame", "part": "tail_left", "every": 4 }`. `part` is the part they follow (a tail's
    tip by default), `at` a point in model coordinates, `every` the ticks between particles, `when` is `"always"`,
    `"moving"`, `"sprinting"` or `"still"`, and `spread` and `velocity` are in blocks. `"dust"` particles take a
    `color` (`"#5FE6FF"`) and `size`.
- Without pivots, they're guessed from each part's size. A part can have a pivot without being in the model:
  the Burger has only a head pivot, so its bun turns with the head.
- `icon.png` (optional): picture for the menu.

#### Custom Ultra detail

Put a plain `ultra.obj` next to your character's `model.obj`, then click **K → Reload**. It can be sparse: export
only the groups you want to change, but include the **whole surface** of each one. For example, `o head` replaces
the entire `head` group; a nose on its own would replace the head, not sit on top of it.

- Match each `o` or `g` name **literally**, including case and prefixes. `right_index` and `fp_right_index` are
  separate groups. To change an existing first-person index finger, replace `fp_right_index`; omitting it keeps
  its original mesh. If the base has no first-person finger, first person uses the ordinary finger instead.
  Don't invent a group name: an unknown name makes the overlay invalid.
- Export in the base model's **original rest pose, coordinates and scale**. Use indices local to `ultra.obj`
  for vertices and for any UVs or normals you supply; faces cannot refer back to indices in `model.obj`.
- Omitted groups keep their High geometry. The overlay inherits the base rig, pivots, grip and materials. Parts
  use the same texture; the loader doesn't read `.mtl` files. On untextured models, replacements use their own vertex colors.

**Limits:** Up to 100,000 rendered polygons per OBJ and 160,000 in the combined Ultra mesh, including first-person
parts. Subtract the groups replaced before adding the new ones. A triangle or quad counts as one; a larger face
with *n* corners counts as *n* − 2. `ultra.obj` is limited to 48 MiB, 64 KiB per line, and 400,000 positions,
UVs and normals each. Bundled overlays are limited to 16 MiB compressed and 48 MiB expanded.

A local `ultra.obj` takes precedence. Without one, the built-in overlay requires the original example folder and
both `model.obj` **and** `character.json` (the rig) to match the shipped files byte for byte. An edited example
or a custom character can supply its own matching `ultra.obj`. If it is invalid, the close-up keeps that
character's High geometry. You don't need a generator for custom files; see [Regenerating bundled assets](#regenerating-bundled-assets)
for the shipped variants.

### Skin characters

- `Name.png`: a normal 64x64 Minecraft skin (old 64x32 skins work too). The file name is its name.
  Slim (3-pixel) arms are detected automatically.
- `Name_talking.png` (optional): the same skin with the mouth drawn open, shown while that player talks.
  Without it, the mod draws an open mouth on the face for you.
- `Name.json` (optional): `name`, `model` (`slim`/`wide`) and `mouth` (where the automatic mouth goes on the
  8x8 face, e.g. `{ "x": 1, "y": 5, "width": 6, "height": 2 }`).

## What gets hidden

For every character: armor, elytra, and heads or pumpkins worn on the head. For 3D characters also capes,
stuck arrows and bee stingers, which would float next to a differently shaped body. Name tags, the Simple Voice
Chat speaker icon, held items (except for characters with `hide_held_items`), parrots and riptide effects still show.
In first person, a 3D character shows its own arm instead of Minecraft's (while your hand is empty, like Minecraft's
arm), drawn a bit bigger than on the character so the hand shows well, with fingers that curl; skin characters show
their skin on it.

## How it works

- `AvatarRendererMixin` records on each player's render state which character to draw, how open its jaw is and
  how far it is bent over.
- `LivingEntityRendererMixin` draws the 3D model instead of the player model (copying the player model's pose
  each frame), leaves out the armor layers, and moves the held-item layer's hands onto the character's hands so
  Minecraft's own item code still handles bows, shields, spears and so on.
- `AbstractClientPlayerMixin` swaps the skin for skin characters.
- `VoiceChatPlugin` is a Simple Voice Chat client plugin. It receives the audio of nearby players, group chat
  and your own microphone. `TalkTracker` opens the mouth on the loud parts of speech (syllables) and closes it in
  the quieter gaps, relative to how loud that person usually is, and `JawAnimator` moves 3D jaws there smoothly.
- `FartEffects` and `MiddleFingerEmote` play the fart and the middle finger, started from the wheel or by the words in
  chat: `PlayerModelMixin` and `CharacterPoses` bend the upper body, raise the arm and make characters waddle, which
  3D characters, held items and the normal player model all follow. `VanillaEmoteParts` adds the finger and eyebrows
  to the normal player model.
- `EmotePlayer` plays emotes: `Emotes` has their animations, written as math (waves, and keyframes blended in
  seconds), and `CharacterPoses.emote` puts them on the player model, turning the head and arms with the body around
  the hips, and leaving the legs to walking while the player moves. Emotes that jump, spin, lie down or sit move the
  whole character where the renderer turns it (`AvatarRendererMixin`). `EmoteMusic` streams your own .ogg files
  through Fabric's sound API.
- `EmoteWheelScreen` submits eight still portraits and one animated center preview. On a cache hit,
  `EmoteIconRenderer` reuses the texture without posing or rendering the player again. Changing equipment, switching
  emotes, reloading models or finishing an Ultra mesh can trigger a redraw. See [Emote wheel](#emote-wheel) for
  each setting's preview distances and center timing.
- `EmoteChat` recognizes deliberate emote actions in chat. `CharacterResolver` draws the sender using the viewer's
  local character choice.
- Elbows and fingers: `EmotePose` has each elbow's bend, the forearm's twist and every finger's curl, and can work
  out an arm reaching for a point (two-joint inverse kinematics, `rightHandAt`). `HandShape` has the hand shapes.
  `CharacterPoses.arms` puts this frame's bends on the render state (`ArmPose`), and `ArmBender` bends a 3D arm's
  corners: the forearm turns at the elbow, blending over a short stretch of the arm, it twists more toward the
  wrist, and each finger turns at its joints. Straight arms with relaxed fingers skip all of that. `VanillaArms` hides
  Minecraft's arm box and draws it again bent in the middle.
- Four-legged characters trot with `CharacterPoses.fourLegs`, and the queen aims with `CharacterPoses.rifle`.
  `TailMotion` bends tails: once per frame it works out each tail's bend at 32 steps along it, and every corner uses
  the two nearest. Glowing parts are drawn at full brightness, and `CharacterParticles` puts the particles from
  character.json where their parts are.
- 3D characters blink, breathe, nod while talking and bob as they walk (`CharacterPoses`). `ModelDetail` builds
  simpler meshes when a model loads. The renderer selects one by [quality and distance](#model-graphics), while
  `EmoteClearance` fits the arms against the original model's shape so moving the camera doesn't change their reach.
- In first person, `AvatarRendererMixin` swaps in a 3D character's own arm, `ItemInHandRendererMixin` and
  `FirstPersonHands` draw it (and raise the middle finger) in front of the camera, and `FartScreen` is a HUD layer
  with the green screen and its bubbles. `CigaretteSmoke` makes the penguin's smoke where the renderer last drew the
  tip of its cigarette (or, when it wasn't drawn, where its head says the tip is).
- Without Simple Voice Chat installed, the mod still works; mouths just don't move.

Other mods that replace the player model (Figura, Entity Model Features and similar) may not work together with
this one.

## Building from source

Gradle must run on **Java 25** (required by Fabric Loom 1.19); the mod itself targets Java 21 like Minecraft 1.21.11.

```
./gradlew build
```

The jar ends up in `build/libs/`.

`./gradlew runClientGameTest` starts a client world and checks the 11 bundled models, character choices, emotes
and talking jaws. The checks include arm clearance, first-person hands, the graphics tiers, wheel portraits and
upgrading a v8 characters folder. Screenshots go to `build/run/clientGameTest/screenshots/`. With Simple Voice Chat
in the test game, the suite also plays voice audio and checks that mouths react.

### Regenerating bundled assets

To rebuild **only the Ultra detail** for a bundled character, run the [offline Ultra generator](tools/UltraCharacterModels.java)
from the repository root with JDK 22 or newer. Its syntax is `java -Xmx1g tools/UltraCharacterModels.java --ultra [exact example folder]`.
Use the case-sensitive folder name from `src/main/resources/assets/playercharacters/examples/`, not the display
name (`Blue` is **67**). For example, to regenerate just Skibidi Toilet:

```sh
java -Xmx1g tools/UltraCharacterModels.java --ultra "Skibidi Toilet"
```

That command writes only `src/main/resources/assets/playercharacters/ultra/Skibidi Toilet/detail.obj.gz`.
Omit the folder argument to regenerate all 11 Ultra variants. Neither form overwrites the base `model.obj`,
`character.json` or `icon.png`, or touches your installed characters.

The separate [base model generator](tools/CharacterModels.java) writes the original models, rigs and icons:
`java tools/CharacterModels.java <outputFolder> [previewFolder] [name]`. The fart sounds are synthesized by
[`tools/make_fart_sounds.py`](tools/make_fart_sounds.py). [`tools/EmoteWheelTextures.java`](tools/EmoteWheelTextures.java)
draws the wheel's wedges, hub and arrows; the character portraits are rendered in game.
