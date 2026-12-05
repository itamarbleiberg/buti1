package com.playercharacters.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.playercharacters.character.CharacterModel;
import com.playercharacters.character.CharacterModel.ArmRig;
import com.playercharacters.character.CharacterModel.Bone;
import com.playercharacters.character.CharacterModel.Finger;
import com.playercharacters.character.CharacterModel.Part;
import com.playercharacters.emote.EmotePose;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.player.PlayerModel;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** Fits emote hands to the character actually being drawn. All distances here are in model space, not screen or world space. */
final class EmoteClearance {
	// Full-detail rest geometry, never the wheel/distance copy. A library reload can discard the old meshes.
	private static final Map<CharacterModel, Profile> MODELS = new WeakHashMap<>();
	private static final Map<PlayerModel, Profile> SKINS = new WeakHashMap<>();
	private static final ThreadLocal<EmoteClearance> WORK = ThreadLocal.withInitial(EmoteClearance::new);
	private static final Vector3f[] NORMALS = normals();
	private static final float EPS = 1.0E-6F;
	private static final float MAX_BEND = (float) Math.toRadians(162);
	private static final int SWEEP_STEPS = 12;

	/** A circumscribed convex envelope: unlike a box it also has cheeks/corners a short arm can reach around. */
	private static Vector3f[] normals() {
		List<Vector3f> dirs = new ArrayList<>();
		for (int x = -1; x <= 1; x++) {
			for (int y = -1; y <= 1; y++) {
				for (int z = -1; z <= 1; z++) {
					if (x != 0 || y != 0 || z != 0) dirs.add(new Vector3f(x, y, z).normalize());
				}
			}
		}
		return dirs.toArray(Vector3f[]::new);
	}

	private static final class Hull {
		final float[] supports = new float[NORMALS.length];
		final Vector3f pivot;

		Hull(Part part) {
			this.pivot = part.pivot();
			Arrays.fill(supports, Float.NEGATIVE_INFINITY);
			include(part);
		}

		void include(@Nullable Part part) {
			if (part == null) return;
			float[] v = part.vertices();
			for (int i = 0; i < v.length; i += 8) {
				float x = v[i] - pivot.x, y = v[i + 1] - pivot.y, z = v[i + 2] - pivot.z;
				for (int j = 0; j < supports.length; j++) supports[j] = Math.max(supports[j], NORMALS[j].dot(x, y, z));
			}
		}
	}

	private static final class Arm {
		final ArmRig rig;
		final Vector3f upper, wrist, axis, palm, palmHalf;
		final @Nullable Vector3f grip;
		final float reach, palmRadius, foreRadius;
		final float[] fingerRadius;

		Arm(Part part, ArmRig rig) {
			this.rig = rig;
			upper = new Vector3f(rig.elbow()).sub(rig.shoulder());
			wrist = new Vector3f(rig.wrist()).sub(rig.elbow());
			axis = wrist.lengthSquared() > EPS * EPS ? new Vector3f(wrist).normalize() : new Vector3f(0, 1, 0);
			// Bound the distal mesh, not the held-item anchor (which need not even lie in the palm).
			Vector3f lo = new Vector3f(rig.wrist()), hi = new Vector3f(lo), v = new Vector3f();
			float[] mesh = part.vertices();
			float thickness = 0, wristDistance = wrist.length();
			for (int i = 0; i < mesh.length; i += 8) {
				v.set(mesh[i], mesh[i + 1], mesh[i + 2]).sub(rig.elbow());
				float along = axis.dot(v);
				if (along >= wristDistance - EPS) {
					lo.min(v.add(rig.elbow()));
					hi.max(v);
				} else if (along > 0) {
					thickness = Math.max(thickness, v.fma(-along, axis).length());
				}
			}
			palmHalf = new Vector3f(hi).sub(lo).mul(0.5F);
			palm = new Vector3f(lo).lerp(hi, 0.5F).sub(rig.elbow());
			reach = upper.length() + palm.length();
			float radius = wrist.distance(palm);
			for (int i = 0; i < mesh.length; i += 8) {
				v.set(mesh[i], mesh[i + 1], mesh[i + 2]).sub(rig.elbow());
				if (axis.dot(v) >= wristDistance - EPS) radius = Math.max(radius, v.distance(palm));
			}
			palmRadius = Math.max(radius, 0.025F * reach);
			foreRadius = Math.max(0.03F * reach, thickness > 0 ? thickness : Math.min(palmRadius, rig.blend() * 1.5F));
			float handSize = palmRadius;
			for (Finger f : rig.fingers()) handSize = Math.max(handSize, palmRadius + f.length());
			Vector3f anchor = part.hand() == null ? null : new Vector3f(part.hand()).sub(rig.elbow());
			// A grip among the fingers should clear too, but an offset configured for a prop isn't hand geometry.
			grip = anchor != null && anchor.distance(palm) <= handSize ? anchor : null;
			fingerRadius = new float[rig.fingers().size()];
			for (int k = 0; k < fingerRadius.length; k++) {
				Finger finger = rig.fingers().get(k);
				float[] f = finger.part().vertices();
				for (int i = 0; i < f.length; i += 8) {
					v.set(f[i], f[i + 1], f[i + 2]).sub(finger.base());
					fingerRadius[k] = Math.max(fingerRadius[k], v.fma(-v.dot(finger.axis()), finger.axis()).length());
				}
			}
		}
	}

	private static final class Profile {
		final Hull[] hulls = new Hull[3]; // body, head, jaw (which moves relative to head)
		final Arm[] arms = new Arm[3]; // right, left, optional modeled gesture replacing the right arm
		final float span;
		final boolean rear;

		Profile(CharacterModel m) {
			rear = m.extras().fourLegs();
			Bone[] bones = {Bone.BODY, Bone.HEAD, Bone.JAW};
			for (int i = 0; i < bones.length; i++) {
				Bone b = bones[i];
				Part main = m.part(b);
				for (Part p : new Part[] {main, m.extras().calmParts().get(b), m.extras().madParts().get(b), m.extras().blinkParts().get(b), m.extras().glowParts().get(b)}) {
					if (p == null) continue;
					if (hulls[i] == null) hulls[i] = new Hull(p);
					else hulls[i].include(p);
				}
			}
			arms[0] = arm(m.part(Bone.RIGHT_ARM), m.extras().rightRig());
			arms[1] = arm(m.part(Bone.LEFT_ARM), m.extras().leftRig());
			arms[2] = arm(m.extras().middleFinger(), null);
			span = shoulderSpan();
		}

		Profile(PlayerModel m) {
			rear = false;
			Part body = box(m.body), head = box(m.head);
			if (body != null) hulls[0] = new Hull(body);
			if (head != null) hulls[1] = new Hull(head);
			arms[0] = boxArm(m.rightArm);
			arms[1] = boxArm(m.leftArm);
			span = shoulderSpan();
		}

		private float shoulderSpan() {
			return arms[0] == null || arms[1] == null ? 0 : Math.abs(arms[0].rig.shoulder().x - arms[1].rig.shoulder().x);
		}

		private static @Nullable Arm arm(@Nullable Part part, @Nullable ArmRig rig) {
			if (part == null || part.vertexCount() == 0) return null;
			if (rig == null) { // A rigid mesh: sample its distal end but never introduce an elbow bend.
				Vector3f end = new Vector3f(part.pivot());
				for (int i = 0; i < part.vertices().length; i += 8) {
					float[] v = part.vertices();
					if (part.pivot().distanceSquared(v[i], v[i + 1], v[i + 2]) > part.pivot().distanceSquared(end)) end.set(v[i], v[i + 1], v[i + 2]);
				}
				rig = simpleRig(part, new Vector3f(part.pivot()).lerp(end, 0.5F), new Vector3f(part.pivot()).lerp(end, 0.8F));
			}
			return new Arm(part, rig);
		}

		private static ArmRig simpleRig(Part p, Vector3f elbow, Vector3f wrist) {
			return new ArmRig(p.pivot(), elbow, wrist, new Vector3f(-1, 0, 0), 0.06F, List.of(), null, null, null);
		}

		private static @Nullable Arm boxArm(ModelPart follows) {
			Part p = box(follows);
			if (p == null) return null;
			float[] v = p.vertices();
			Vector3f lo = new Vector3f(v[0], v[1], v[2]), hi = new Vector3f(v[56], v[57], v[58]);
			Vector3f elbow = new Vector3f(lo).lerp(hi, 0.5F); // same cube midpoint and -X hinge as VanillaArms
			return new Arm(p, simpleRig(p, elbow, new Vector3f(elbow.x, hi.y - 0.12F * (hi.y - lo.y), elbow.z)));
		}

		/** Read the baked cube (classic and slim differ) only when building the skin's profile. */
		private static @Nullable Part box(ModelPart part) {
			Part[] result = {null};
			PartPose rest = part.getInitialPose();
			Vector3f p = new Vector3f(rest.x(), rest.y(), rest.z()).div(16);
			part.visit(new PoseStack(), (stack, path, index, c) -> {
				if (!path.isEmpty() || index != 0) return;
				float[] v = new float[8 * 8];
				for (int j = 0; j < 8; j++) {
					v[j * 8] = p.x + ((j & 4) == 0 ? c.minX : c.maxX) / 16;
					v[j * 8 + 1] = p.y + ((j & 2) == 0 ? c.minY : c.maxY) / 16;
					v[j * 8 + 2] = p.z + ((j & 1) == 0 ? c.minZ : c.maxZ) / 16;
				}
				result[0] = new Part(v, new int[8], p, null);
			});
			return result[0];
		}
	}

	// Render-thread scratch shared by the two arms in one setupAnim. Nothing is written to a mesh or retained on an emote.
	private Profile profile;
	private final float[][] planes = new float[3][NORMALS.length * 4];
	private int count;
	private final Quaternionf original = new Quaternionf(), shoulder = new Quaternionf(), frame = new Quaternionf(), lower = new Quaternionf(), delta = new Quaternionf();
	private final Vector3f at = new Vector3f(), elbow = new Vector3f(), goal = new Vector3f(), pole = new Vector3f(), lane = new Vector3f();
	private final Vector3f twistedPalm = new Vector3f(); // elbow-relative, before the elbow and shoulder turn
	private final Vector3f a = new Vector3f(), c = new Vector3f(), point = new Vector3f();
	private final Vector3f[] digits = new Vector3f[10]; // midpoints and tips in the twisted forearm's local space
	private final Quaternionf seed = new Quaternionf(), torso = new Quaternionf(), spin = new Quaternionf();
	private final Vector3f boxX = new Vector3f(), boxY = new Vector3f(), boxZ = new Vector3f();
	private final Vector3f startDir = new Vector3f(), endDir = new Vector3f(), travelAxis = new Vector3f();
	private float travelAngle, band, contact;

	private EmoteClearance() {
		Arrays.setAll(digits, i -> new Vector3f());
	}

	static EmoteClearance prepare(PlayerModel m, @Nullable CharacterModel model, float jaw) {
		EmoteClearance work = WORK.get();
		work.profile = model == null ? SKINS.computeIfAbsent(m, Profile::new) : MODELS.computeIfAbsent(model, Profile::new);
		work.poseHulls(m, model == null ? 0 : model.jawOpenRadians() * jaw);
		work.torso.rotationZYX(m.body.zRot, m.body.yRot, m.body.xRot);
		return work;
	}

	private static Vector3f joint(ModelPart part, Vector3f pivot, Vector3f out) {
		PartPose rest = part.getInitialPose();
		return out.set(pivot).add((part.x - rest.x()) / 16, (part.y - rest.y()) / 16, (part.z - rest.z()) / 16);
	}

	private void poseHulls(PlayerModel model, float jaw) {
		count = 0;
		for (int i = 0; i < profile.hulls.length; i++) {
			Hull h = profile.hulls[i];
			if (h == null || !Float.isFinite(h.supports[0])) continue;
			ModelPart follows = i == 0 ? model.body : model.head;
			frame.rotationZYX(follows.zRot, follows.yRot, follows.xRot);
			Vector3f pivot = i == 2 && profile.hulls[1] != null ? profile.hulls[1].pivot : h.pivot;
			joint(follows, pivot, at);
			at.add(frame.transform(a.set(h.pivot).sub(pivot)));
			if (i == 2) frame.rotateX(jaw); // first open about the hinge, then carry the hinge with the head
			float[] p = planes[count++];
			for (int j = 0; j < NORMALS.length; j++) {
				frame.transform(NORMALS[j], a);
				int k = 4 * j;
				p[k] = a.x; p[k + 1] = a.y; p[k + 2] = a.z; p[k + 3] = h.supports[j] + a.dot(at);
			}
		}
	}

	void fit(ModelPart part, ArmPose pose, boolean right, boolean rigid, boolean replacement, @Nullable EmotePose emote, float weight, float gesture) {
		Arm arm = profile.arms[replacement ? 2 : right ? 0 : 1];
		if (arm == null || arm.reach < EPS || !part.visible) return;
		int side = right ? -1 : 1;
		joint(part, arm.rig.shoulder(), at);
		original.rotationZYX(part.zRot, part.yRot, part.xRot);
		shoulder.set(original);
		float bend = rigid ? 0 : pose.bend;
		float twist = rigid ? 0 : right ? pose.twist : -pose.twist;
		spin.rotationAxis(twist, arm.axis);
		spin.transform(arm.palm, twistedPalm); // elbow -> actual palm, including the signed forearm twist
		for (int i = 0; i < arm.fingerRadius.length; i++) {
			Finger f = arm.rig.fingers().get(i);
			Vector3f mid = digits[2 * i], tip = digits[2 * i + 1];
			ArmBender.fingerSpine(f, pose.curl[f.role().ordinal()], mid, tip, a);
			spin.transform(mid.sub(arm.rig.elbow()));
			spin.transform(tip.sub(arm.rig.elbow()));
		}
		EmotePose.HandGoal intent = emote == null ? null : right ? emote.rightGoal : emote.leftGoal;
		float spatial = intent == null || rigid ? 0 : intent.weight * emote.weight * (1 - gesture);
		// Use the posed torso frame, not the authored Euler angles: those may be only partly blended in.
		// On a rearing animal only the body itself gets the extra pitch; the front legs ride along without it.
		frame.set(torso);
		if (profile.rear && emote != null) frame.rotateX(CharacterPoses.REAR_UP * emote.weight);
		lower.rotationAxis(bend, arm.rig.hinge()).transform(twistedPalm, a).add(arm.upper);
		original.transform(a);
		float back = frame.transformInverse(a, c).z / arm.reach;
		float pass = intent == null ? 0 : intent.pass * emote.weight * (1 - gesture);
		boolean swung = pass != 0 && (back + pass) * Math.signum(pass) > 0 && a.lengthSquared() > EPS * EPS;
		if (swung) {
			// Keep the same elbow bend and arm length. Only swing the real palm onto its intended side.
			back += (-pass - back) * Math.min(1, 5 * Math.abs(pass));
			c.z = back * arm.reach;
			if (c.lengthSquared() > EPS * EPS) shoulder.premul(delta.rotationTo(a.normalize(), frame.transform(c.normalize())));
		}
		if (intent != null) back += (intent.target.z - back) * spatial;
		back = clamp(3 * back, -1, 1);
		// Between front and back the lane goes around this shoulder, never through the middle of the torso.
		float width = clamp(profile.span / arm.reach - 0.65F, 0, 1);
		float paired = intent == null ? 0 : spatial * intent.paired;
		float open = intent == null ? 0 : clamp(1 - 2 * Math.abs(intent.target.x), 0, 1);
		float outward = 1 - (0.75F - 0.65F * width) * Math.abs(back);
		outward += paired * (0.04F + 1.5F * open - outward);
		frame.transform(lane.set(side * outward, 0, back + paired * (-1 - back)).normalize());
		if (spatial > 0) {
			goal.set(intent.target).mul(arm.reach);
			if (intent.paired > 0 && profile.span > 0) {
				// Spend the available reach first on getting in FRONT, then on closing the palms. A very wide
				// character can still open and close on the front corners without stretching to its midline.
				float close = Math.min(0.48F * arm.reach, Math.max(0, 0.5F * profile.span - 0.8F * arm.palmRadius));
				float across = close - open * (0.62F + 0.50F * width) * arm.reach;
				goal.x += intent.paired * (-side * across - goal.x);
				goal.z -= intent.paired * 0.23F * width * arm.reach;
			}
			frame.transform(goal).add(at);
			frame.transform(intent.pole, pole);
			if (intent.contact != 0 || intent.paired > 0) {
				boolean free = intent.contact == 0;
				frame.transform(c.set(side * (0.30F + 0.65F * width), 0, free ? -1 : -Math.signum(intent.contact)).normalize());
				surface(goal, c, (free ? 1 : 0.25F) * arm.palmRadius, arm.reach, free ? intent.paired : Math.abs(intent.contact), free);
			}
			float fitted = reach(arm, twistedPalm, bend);
			original.slerp(shoulder, spatial, shoulder);
			bend += (fitted - bend) * spatial;
		}
		// Steer along ONE continuous path from the authored pose around the chosen side. Searching for the nearest
		// free angle independently each frame can put a hand above a thin jaw one frame and below it the next.
		contact = intent == null ? 0 : spatial * Math.abs(intent.contact);
		band = (0.12F - 0.09F * contact) * arm.reach;
		float risk = collision(arm, bend);
		if (risk == 0 && spatial == 0 && !swung) return; // keep clear angle-authored poses bit-for-bit
		float authoredBend = bend;
		seed.set(shoulder);
		if (risk > 0) bend = avoid(arm, authoredBend, risk);
		// Fade the surface correction in from the untouched idle rig, not from a fresh gap every blended frame.
		float avoidance = ArmBender.smooth(Math.min(1, 4 * weight));
		seed.slerp(shoulder, avoidance, delta).normalize().getEulerAnglesZYX(a);
		if (a.isFinite()) {
			part.setRotation(a.x, a.y, a.z);
			if (!rigid) pose.bend = authoredBend + (bend - authoredBend) * avoidance;
		}
	}

	/** Solve with the actual off-axis bind vectors and hinge. Only the two joint rotations change. */
	private float reach(Arm arm, Vector3f fore, float bend) {
		Vector3f u = arm.upper, hinge = arm.rig.hinge();
		goal.sub(at);
		float d2 = goal.lengthSquared();
		if (d2 < EPS * EPS) return bend;
		float parallel = u.dot(hinge) * fore.dot(hinge);
		float x = u.dot(fore) - parallel, y = u.dot(c.set(hinge).cross(fore));
		float mag = (float) Math.hypot(x, y);
		if (mag > EPS * arm.reach * arm.reach) {
			// |u + rotate(hinge, bend) fore|²: solve its cosine on the folding branch, clamping unreachable requests.
			float cosine = (0.5F * (d2 - u.lengthSquared() - fore.lengthSquared()) - parallel) / mag;
			bend = clamp((float) (Math.atan2(y, x) + Math.acos(clamp(cosine, -1, 1))), 0, MAX_BEND);
		}
		goal.normalize();
		delta.rotationAxis(bend, hinge).transform(fore, a).add(u);
		shoulder.transform(a);
		if (a.lengthSquared() < EPS * EPS) return bend;
		shoulder.premul(delta.rotationTo(a.normalize(), goal));
		// Roll about the reach direction to place the elbow on its authored side, preserving the solved hand point.
		shoulder.transform(u, a);
		a.fma(-a.dot(goal), goal);
		pole.fma(-pole.dot(goal), goal);
		float stability = Math.min(1, a.length() / (0.08F * arm.reach)) * Math.min(1, pole.length() / 0.12F);
		float roll = (float) Math.atan2(goal.dot(c.set(a).cross(pole)), a.dot(pole));
		shoulder.premul(delta.rotationAxis(stability * roll, goal));
		return bend;
	}

	/** Cast through the posed envelopes to their outermost front (or back), including the thickness of the hand. */
	private void surface(Vector3f target, Vector3f ray, float radius, float reach, float amount, boolean outwardOnly) {
		float sum = 0, offset = 0, coverage = 0;
		for (int h = 0; h < count; h++) {
			float[] p = planes[h];
			float exit = Float.POSITIVE_INFINITY;
			for (int i = 0; i < p.length; i += 4) {
				float speed = ray.dot(p[i], p[i + 1], p[i + 2]);
				if (speed > EPS) exit = Math.min(exit, (p[i + 3] + radius - target.dot(p[i], p[i + 1], p[i + 2])) / speed);
			}
			float travel = clamp(exit, -0.30F * reach, reach);
			point.set(target).fma(travel, ray);
			// Fade at the edge of the silhouette instead of abruptly latching onto (or releasing) its front face.
			float miss = 0;
			for (int i = 0; i < p.length; i += 4) miss = Math.max(miss, point.dot(p[i], p[i + 1], p[i + 2]) - p[i + 3] - radius);
			float overlap = ArmBender.smooth(clamp(1 - miss / (0.2F * reach), 0, 1));
			if (overlap > 0) {
				float w = overlap * (float) Math.exp(8 * travel / reach); // frontmost of overlapping head, jaw and body
				sum += w;
				offset += w * travel;
				coverage = Math.max(coverage, overlap);
			}
		}
		if (sum > 0) target.fma(amount * coverage * (outwardOnly ? Math.max(0, offset) : offset) / sum, ray);
	}

	private float avoid(Arm arm, float bend, float risk) {
		shoulder.transform(lower.rotationAxis(bend, arm.rig.hinge()).transform(twistedPalm, startDir).add(arm.upper));
		if (startDir.lengthSquared() < EPS * EPS) return bend;
		startDir.normalize();
		endDir.set(lane).fma(0.28F, startDir).normalize();
		travelAngle = startDir.angle(endDir);
		startDir.cross(endDir, travelAxis);
		if (travelAxis.lengthSquared() < EPS * EPS) {
			// Exactly opposite directions: go around in the character's horizontal plane.
			frame.transform(travelAxis.set(0, 1, 0));
			travelAxis.fma(-travelAxis.dot(startDir), startDir);
			if (travelAxis.lengthSquared() < EPS * EPS) return bend;
		}
		travelAxis.normalize();
		// Integrate the unsafe portion of the sweep from its outside end. Soft margins on both the samples
		// and starting pose let a grazing hand move continuously instead of switching discrete candidates.
		float last = collision(arm, steer(arm, bend, 1)), amount = 0;
		for (int i = SWEEP_STEPS - 1; i >= 0; i--) {
			float unsafe = Math.max(last, i == 0 ? risk : collision(arm, steer(arm, bend, (float) i / SWEEP_STEPS)));
			amount += (last + unsafe) * 0.5F / SWEEP_STEPS;
			last = unsafe;
		}
		return steer(arm, bend, Math.min(1, risk * (amount + 0.5F / SWEEP_STEPS)));
	}

	/** Swing the palm toward the exterior lane; unfold only as the arm uses up the available swing. */
	private float steer(Arm arm, float bend, float t) {
		bend *= 1 - t * t;
		delta.rotationAxis(t * travelAngle, travelAxis).transform(startDir, endDir);
		lower.rotationAxis(bend, arm.rig.hinge()).transform(twistedPalm, a).add(arm.upper);
		seed.transform(a);
		shoulder.set(seed);
		if (a.lengthSquared() > EPS * EPS) shoulder.premul(delta.rotationTo(a.normalize(), endDir));
		return bend;
	}

	private float collision(Arm arm, float bend) {
		shoulder.transform(arm.upper, elbow).add(at);
		lower.set(shoulder).rotateAxis(bend, arm.rig.hinge());
		// The hand's thickness normal to a cheek can be much less than its diagonal. Carry its cached box
		// through BOTH the forearm twist and elbow/shoulder rotations so the palm can actually touch.
		delta.set(lower).mul(spin);
		delta.transform(boxX.set(arm.palmHalf.x, 0, 0));
		delta.transform(boxY.set(0, arm.palmHalf.y, 0));
		delta.transform(boxZ.set(0, 0, arm.palmHalf.z));
		float risk = probe(lower.transform(twistedPalm, a).add(elbow), arm.palmRadius, true);
		if (arm.grip != null) risk = Math.max(risk, probe(delta.transform(arm.grip, a).add(elbow), 0.01F * arm.reach));
		risk = Math.max(risk, probe(lower.transform(arm.wrist, a).add(elbow), arm.foreRadius));
		for (int i = 0; i < arm.fingerRadius.length && risk < 1; i++) {
			if (arm.fingerRadius[i] == 0) continue;
			for (int j = 0; j < 2; j++) risk = Math.max(risk, probe(lower.transform(digits[2 * i + j], a).add(elbow), arm.fingerRadius[i]));
		}
		// The shoulder is an attachment, not a collision. Give the elbow some room to nest in the sleeve.
		risk = Math.max(risk, (0.8F - 0.35F * contact) * probe(lower.transform(arm.wrist, a).mul(0.55F).add(elbow), arm.foreRadius));
		return Math.max(risk, (0.5F - 0.35F * contact) * probe(elbow, 0.65F * arm.foreRadius));
	}

	/** 1 inside, 0 clear, with a soft shoulder-to-hand-scaled margin outside the mesh. */
	private float probe(Vector3f p, float radius) {
		return probe(p, radius, false);
	}

	private float probe(Vector3f p, float radius, boolean palm) {
		float risk = 0;
		for (int h = 0; h < count; h++) {
			float[] faces = planes[h];
			float outside = Float.NEGATIVE_INFINITY;
			for (int i = 0; i < faces.length && outside < band; i += 4) {
				float x = faces[i], y = faces[i + 1], z = faces[i + 2];
				float size = palm ? Math.min(radius, Math.abs(boxX.dot(x, y, z)) + Math.abs(boxY.dot(x, y, z)) + Math.abs(boxZ.dot(x, y, z))) : radius;
				outside = Math.max(outside, p.dot(x, y, z) - faces[i + 3] - size);
			}
			risk = Math.max(risk, ArmBender.smooth(clamp(1 - outside / band, 0, 1)));
		}
		return risk;
	}

	private static float clamp(float f, float lo, float hi) {
		return Math.max(lo, Math.min(hi, f));
	}
}
