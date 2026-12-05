import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.Deflater;
import java.util.zip.GZIPOutputStream;

/**
 * Offline only, JDK 22+ source launcher, from the repository root:
 * {@code java -Xmx1g tools/UltraCharacterModels.java --ultra [exact example folder]}.
 * Reads the shipped OBJ inventory, writes ONLY ultra/<example>/detail.obj.gz. No base triplets, rig files,
 * Gradle tasks, installed characters or game dependencies. The normal CharacterModels command never calls this.
 * Each entry is the entire articulated surface in the source pose, not a decal to draw over the High group.
 */
public final class UltraCharacterModels extends CharacterModels {
	static final Path ASSETS = Path.of("src/main/resources/assets/playercharacters");
	static final V X = v(1, 0, 0), Y = v(0, 1, 0), Z = v(0, 0, 1);
	static final double TAU = 2 * Math.PI;

	public static void main(String[] args) throws IOException {
		if (args.length < 1 || args.length > 2 || !args[0].equals("--ultra")) {
			throw new IllegalArgumentException("Usage: java -Xmx1g tools/UltraCharacterModels.java --ultra [exact example folder]");
		}
		boolean matched = false;
		for (Design d : designs()) {
			if (args.length == 2 && !args[1].equals(d.name())) continue;
			matched = true;
			Map<String, Integer> high = inventory(ASSETS.resolve("examples").resolve(d.name()).resolve("model.obj"));
			Map<String, Mesh> parts = buildReplacements(d);
			if (!high.keySet().containsAll(parts.keySet())) throw new IOException("Unknown OBJ group in " + d.name());
			var groups = new LinkedHashMap<String, Packed>();
			int source = high.values().stream().mapToInt(i -> i).sum(), composed = source, sidecar = 0;
			for (String name : high.keySet()) { // ordered as in the bundled source, no synthetic part names
				if (!parts.containsKey(name)) continue;
				Packed group = pack(parts.get(name));
				int count = group.faces.size();
				if (count == 0) throw new IOException("Empty replacement: " + d.name() + "/" + name);
				groups.put(name, group);
				sidecar += count;
				composed += count - high.get(name);
			}
			if (sidecar > 100_000 || composed > 160_000) throw new IOException(d.name() + " over budget: " + sidecar + " / " + composed);
			Path file = ASSETS.resolve("ultra").resolve(d.name()).resolve("detail.obj.gz");
			writeSidecar(file, groups);
			System.out.printf(Locale.ROOT, "%s: %d/%d groups, %d sidecar quads; composed %d -> %d; %,d bytes%n",
				d.name(), groups.size(), high.size(), sidecar, source, composed, Files.size(file));
		}
		if (!matched) throw new IllegalArgumentException("No built-in folder named " + args[1]);
	}

	static Map<String, Integer> inventory(Path obj) throws IOException {
		var counts = new LinkedHashMap<String, Integer>();
		try (BufferedReader r = Files.newBufferedReader(obj)) {
			String group = "body";
			for (String line; (line = r.readLine()) != null;) {
				if (line.startsWith("o ") || line.startsWith("g ")) group = line.substring(2).trim();
				else if (line.startsWith("f ")) {
					int n = line.trim().split("\\s+").length - 1;
					counts.merge(group, n <= 4 ? 1 : n - 2, Integer::sum);
				}
			}
		}
		return counts;
	}

	static boolean limb(String g) {
		return g.equals("right_arm") || g.equals("left_arm") || g.equals("middle_finger") || isHandPart(g) && !g.endsWith("_hand");
	}

	static boolean replace(Design d, String name) {
		String g = name.startsWith("fp_") ? name.substring(3) : name;
		if (limb(g) || g.equals("head") || g.equals("jaw")) return true;
		if (g.equals("body")) return d instanceof Burger || d instanceof SpongeBob || d instanceof SkibidiToilet || d instanceof Penguin;
		if (g.equals("glow_head") && d instanceof BlackWolf) return true; // complete eyes AND forehead runes
		// Penguin's quiet lids sit over its new irises; the static quiet brows on Burger and Skibidi fall back.
		return g.startsWith("mad_") || g.startsWith("blink_") || d instanceof Penguin && g.equals("calm_head");
	}

	static Map<String, Mesh> buildReplacements(Design d) {
		var selected = new LinkedHashMap<String, Mesh>();
		try {
			// Preserve each original maker's intentional flats and its separate bespoke FP construction. These
			// factors resample the actual distance functions, splines and painters, not their OBJ triangles.
			detailScale = d instanceof WhiteQueen ? .93 : d instanceof SkinnyAlien ? .86 : d instanceof Alien ? .84 :
				d instanceof BlackWolf ? .85 : d instanceof Penguin ? .84 : d instanceof Burger ? .82 : d instanceof SixSeven ? .70 : .78;
			portraitDensity = 2;
			Map<String, Mesh> world = d.build();
			boolean bespoke = world.containsKey("fp_right_arm");
			world.forEach((g, m) -> { if (replace(d, g)) selected.put(g, m); });
			if (!bespoke) {
				detailScale = d instanceof SkinnyAlien ? .565 : d instanceof Alien ? .56 : d instanceof Penguin ? .568 : .50;
				portraitDensity = 1;
				Map<String, Mesh> hands = fineHands(d);
				hands.forEach((g, m) -> { if (limb(g)) { addFineDetail(m); selected.put("fp_" + g, m); } });
			}
		} finally {
			detailScale = 1;
			portraitDensity = 1;
		}
		selected.forEach((name, m) -> dress(d, name, m));
		return selected;
	}

	/** Don't spend a second high-resolution 3D grid on the most expensive *discarded* torsos/legs. */
	static Map<String, Mesh> fineHands(Design d) {
		var hands = new LinkedHashMap<String, Mesh>();
		for (int s : new int[]{-1, 1}) {
			String arm = s < 0 ? "right_arm" : "left_arm";
			if (d instanceof Alien a) {
				hands.put(arm, Alien.buildArm(s));
				a.addHand(hands, s);
			} else if (d instanceof SkinnyAlien a) {
				hands.put(arm, finish(SkinnyAlien.armMesh(s), (p,n,m,e) -> a.paint(p,n,m,e,"arm")));
				a.addHand(hands, s);
			} else if (d instanceof Robot r) {
				hands.put(arm, finish(Robot.armMesh(s), (p,n,m,e) -> r.paintLimb(p,n,m)));
				r.addHand(hands, s);
			} else if (d instanceof SpongeBob b) {
				hands.put(arm, finish(SpongeBob.arm(s), b::paintBody));
				b.addHand(hands, s);
			} else if (d instanceof SixSeven b) {
				hands.put(arm, finish(SixSeven.arm(s), b::paint));
				b.addHand(hands, s);
			} else return d.build();
		}
		if (d instanceof Alien) hands.forEach((g, m) -> {
			finish(m, (p,n,mat,e) -> Alien.shade(mat,g,p,n,e));
			Alien.hunch(g, m);
		});
		return hands;
	}

	// ---------------- Selected surface treatments. Palette values below are vertex colors, not runtime materials.
	static void dress(Design d, String name, Mesh full) {
		boolean fp = name.startsWith("fp_");
		String g = fp ? name.substring(3) : name;
		int s = g.startsWith("right_") || g.equals("middle_finger") ? -1 : 1;
		FingerSpec finger = d.fingerSpecs.get(g);
		if (g.equals("head")) {
			seatCatchlights(d, full);
			if (d instanceof SkibidiToilet) orientHairCap(full);
		}
		Mesh inlay = new Mesh();
		for (int i = 0; i < full.pos.size(); i++) {
			full.color.set(i, pigment(d, g, full.pos.get(i), full.nrm.get(i), full.material.get(i), full.color.get(i)));
		}
		if (d instanceof Alien) alien(inlay,g,s,finger);
		else if (d instanceof Robot) robot(inlay,g,s,finger,fp);
		else if (d instanceof Frog) frog(inlay,g,s,finger);
		else if (d instanceof Burger) burger(inlay,g,s,finger);
		else if (d instanceof Penguin) penguin(inlay,g,s,finger);
		else if (d instanceof SpongeBob) sponge(inlay,g,s,finger);
		else if (d instanceof SkinnyAlien) skinny(inlay,g,s,finger);
		else if (d instanceof SixSeven) bricks(inlay,g,s,finger,fp);
		else if (d instanceof WhiteQueen) queen(inlay,g,s,finger);
		else if (d instanceof BlackWolf) wolf(inlay,g,s,finger,fp);
		else if (d instanceof SkibidiToilet) porcelain(inlay,g,s,finger,fp);
		if (g.startsWith("blink_")) blinkSeam(d, inlay);
		inlay.orientQuads();
		// Mesh.append assigns one material and drops colors. Finish the new paint explicitly, retaining
		// every original vertex's analytic material boundaries and the base group's full geometry.
		full.append(inlay, 0);
		for (int i = 0; i < inlay.pos.size(); i++) {
			int col = inlay.material.get(i);
			double spec = .085 * Math.pow(Math.max(0, inlay.nrm.get(i).dot(v(-.36,.64,.68))), 9);
			full.color.add(rgb(((col >> 16) & 255)/255. + spec, ((col >> 8) & 255)/255. + spec, (col & 255)/255. + spec));
		}
	}

	static int blend(int a, int b, double t) {
		t = clamp01(t);
		return (int)Math.round(lerp(a >> 16, b >> 16, t)) << 16 |
			(int)Math.round(lerp((a >> 8) & 255, (b >> 8) & 255, t)) << 8 | (int)Math.round(lerp(a & 255, b & 255, t));
	}
	static double[] dye(double[] c, int col, double amount) {
		return mix(c, rgb((col>>16)/255., ((col>>8)&255)/255., (col&255)/255.), clamp01(amount));
	}
	static double wave(double t) { return .5 + .5*Math.cos(t * TAU); }
	static double[] shadeBy(double[] c, double k) { return rgb(c[0]*k, c[1]*k, c[2]*k); }
	static double veins(V p, double pitch) {
		return Math.pow(wave(p.x()*pitch + p.y()*pitch*.36 + noise(p.mul(18))*.60), 7);
	}
	static double thread(V p) { return wave(115*p.x() + 34*p.z()) * wave(97*p.y() - 25*p.z()); }
	static double[] pigment(Design d, String g, V p, V n, int m, double[] c) {
		double x = p.x(), y = p.y(), z = p.z();
		if (d instanceof Alien && m == Alien.SKIN && c[1] > .20) {
			double nacre = .17 + .17*noise(p.mul(11)) + .12*Math.abs(n.x());
			c = dye(c, 0xa2c5b8, nacre);
			return dye(c, 0x526e74, .35 * veins(p, 19) * smoothstep(.015,.12,Math.abs(x)));
		}
		if (d instanceof SkinnyAlien && m == SkinnyAlien.SKIN && c[1] > .15) {
			double sinew = wave(x*49 + z*37 + 1.1*Math.sin(y*24) + .5*noise(p.mul(31)));
			return dye(shadeBy(c,.91 + .13*sinew), 0x923e29, .26*Math.pow(1-sinew,5));
		}
		if (d instanceof Robot && m == Robot.METAL && c[0] > .30) {
			return dye(c, n.y() > .08 ? 0xc5dce2 : 0x507c91, .22 + .19*wave(y*36 + .4*x));
		}
		if (d instanceof Frog && m == Frog.SKIN && c[1] > c[0]) {
			double cells = noise(p.mul(31)) + .25*noise(p.mul(69));
			double sideMask = .27 + .73*smoothstep(.055,.17,Math.abs(x));
			return dye(dye(c,0x278659,.23),0xd0d35c,.52*sideMask*smoothstep(.25,.57,cells));
		}
		if (d instanceof Burger) {
			if (g.equals("jaw") && m == Burger.BUN && y > Burger.TOP_BASE_Y + .02) {
				double crust = noise(p.mul(11)) + .5*noise(p.mul(37));
				return dye(dye(c,0x9a4117,.48*smoothstep(-.15,.52,crust)),0xffc47c,.48*smoothstep(.22,.60,-crust));
			}
			if (g.equals("body") && y > .735 && y < .813 && c[0] < .64) return dye(c,0x43261e,.68*veins(p,12));
			if (m == Burger.GLOVE) return dye(c,0xd6bbb2,.26*thread(p));
		}
		if (d instanceof Penguin && (m == Penguin.FEATHER || m == Penguin.BLACK) && !g.equals("jaw")) {
			double barbs = wave(z*41 + Math.abs(x)*35 + y*5 + .42*noise(p.mul(21)));
			return dye(c, c[0] > .5 ? 0xd8d7c7 : 0x405472, (c[0] > .5 ? .20 : .44) * barbs);
		}
		if (d instanceof SpongeBob) {
			if (g.equals("body") && y < .436 && m != SpongeBob.TIE) {
				double twill = wave(y*64 + Math.abs((x + .003) % .036 - .018)*48 + z*9);
				return dye(c,0xd19d61,.33*twill);
			}
			if (m == SpongeBob.TIE) return dye(c,0x891f35,.45*wave(y*43-x*22));
			if (!g.equals("body") && (m == SpongeBob.SPONGE || m == SpongeBob.SKIN) && c[0]>.55 && c[1]>.38) {
				double cell = noise(p.mul(51)) + .43*noise(p.mul(95));
				return dye(c,0xe7ac38,(.12+.20*smoothstep(.19,.30,Math.abs(x)))*smoothstep(.21,.61,cell));
			}
		}
		if (d instanceof SixSeven && m == SixSeven.STUD) return dye(c,0x72affd,.25 * Math.max(0,n.y()) + .13);
		if (d instanceof WhiteQueen && m == WhiteQueen.IVORY && c[0]>.65) {
			return dye(c,0xc8a89f,.24*veins(p,8) + .08*(1-n.y()));
		}
		if (d instanceof BlackWolf && m == BlackWolf.FUR) {
			double guard = wave(x*44 + y*20 + z*32 + .6*noise(p.mul(19)));
			return dye(c,0x71869e,.38*guard*guard*(.55 + .45*n.y()));
		}
		if (d instanceof SkibidiToilet) {
			if (m == SkibidiToilet.HAIR) return dye(c,0xba8058,.42*veins(p,33));
			if (m == SkibidiToilet.FACE && z > .12 && y < 1.535 && c[1] > .18) {
				return dye(c,0x5b4440,.36*smoothstep(.12,.50,noise(p.mul(85)))*smoothstep(1.55,1.43,y));
			}
			if (m == SkibidiToilet.RUBBER) return shadeBy(c,.84 + .31*thread(p));
		}
		return c;
	}

	// ---------------- Relief and optics, sampled *on* the analytic sculpt
	interface Patch { V at(double u, double w); }
	/** Exact ellipse/ball front, not a disc hung in front of a face. */
	static Patch lens(V center, V r, V direction, double scale) {
		V d = v(direction.x()/r.x(), direction.y()/r.y(), direction.z()/r.z()).norm();
		V x = Y.cross(d).norm(), y = d.cross(x);
		return (u,w) -> {
			V t = d.mul(Math.sqrt(Math.max(0,1-u*u-w*w))).add(x.mul(u)).add(y.mul(w));
			return center.add(v(r.x()*t.x(),r.y()*t.y(),r.z()*t.z()).mul(scale));
		};
	}

	/** Keep the old sculpted highlights on the glass, rather than poking through a closed or angry lid. */
	static void seatCatchlights(Design d, Mesh head) {
		if (!(d instanceof SixSeven || d instanceof SpongeBob || d instanceof Alien)) return;
		for (int i=0;i<head.pos.size();i++) {
			int mat=head.material.get(i); V p=head.pos.get(i);
			if (d instanceof Alien) {
				if (mat==Alien.GLINT) head.pos.set(i,p.sub(rotX(v(0,0,.005),Alien.HEAD_TILT)));
				continue;
			}
			boolean toy=d instanceof SixSeven;
			if (mat!=(toy?SixSeven.EYE_WHITE:SpongeBob.EYE_WHITE)) continue;
			V c=toy?(p.x()<0?SixSeven.SIX_EYE:SixSeven.SEVEN_EYE):SpongeBob.EYE.withX(Math.copySign(SpongeBob.EYE.x(),p.x()));
			V r=toy?SixSeven.EYE_R:SpongeBob.EYE_R, q=p.sub(c);
			double radial=v(q.x()/r.x(),q.y()/r.y(),q.z()/r.z()).len();
			if(radial>1.007) head.pos.set(i,c.add(q.mul((1.007+.05*(radial-1.007))/radial)));
		}
	}

	static void blinkSeam(Design d, Mesh m) {
		if (d instanceof Robot || d instanceof SkibidiToilet) return; // shutters and modeled folds respectively
		for (int s:new int[]{-1,1}) {
			Patch shell; double width; int edge;
			if (d instanceof Alien) {
				Patch local=lens(v(0,0,0),Alien.EYE_R,Z,1.164);
				shell=(u,w)->{
					V p=rotY(rotZ(local.at(u,w),Alien.EYE_ROLL),Alien.EYE_YAW).add(Alien.EYE_C).add(v(0,0,-.006));
					return Alien.headPose(p.withX(s*p.x()));
				}; width=.0016; edge=0x5e675e;
			} else if (d instanceof Frog) {
				shell=lens(Frog.EYE_L.withX(s*Frog.EYE_L.x()).add(v(0,.004,.010)),v(.058,.056,.058),Z,1.125);width=.0018;edge=0x437137;
			} else if (d instanceof Burger) {
				shell=lens(v(s*.115,1.07,.325),v(.05,.088,.075),Z,1.103);width=.0023;edge=0xa35e30;
			} else if (d instanceof Penguin) {
				shell=lens(Penguin.EYE.withX(s*Penguin.EYE.x()),Penguin.EYE_R,Z,1.134);width=.00145;edge=0x667183;
			} else if (d instanceof SpongeBob) {
				shell=lens(SpongeBob.EYE.withX(s*SpongeBob.EYE.x()),SpongeBob.EYE_R,Z,1.084);width=.0026;edge=0xc19c38;
			} else if (d instanceof SixSeven) {
				shell=lens(s<0?SixSeven.SIX_EYE:SixSeven.SEVEN_EYE,SixSeven.EYE_R,Z,1.205);width=.0024;edge=0x25467c;
			} else if (d instanceof WhiteQueen) {
				shell=lens(WhiteQueen.EYE.withX(s*WhiteQueen.EYE.x()),WhiteQueen.EYE_R,Z,1.06*1.145);width=.0011;edge=0xa2857c;
			} else if (d instanceof SkinnyAlien) {
				shell=lens(SkinnyAlien.EYE.withX(s*SkinnyAlien.EYE.x()),v(.018,.0145,.013),Z,1.125);width=.0009;edge=0x91672f;
			} else {
				V r=BlackWolf.EYE_R;
				shell=lens(BlackWolf.EYE.withX(s*BlackWolf.EYE.x()),v(1.2*r.x(),1.6*r.y(),1.25*r.z()),Z,1.155);width=.0012;edge=0x637488;
			}
			List<V> pts=new ArrayList<>(); double[] rr=new double[15];
			for(int k=0;k<rr.length;k++) {
				double t=k/(rr.length-1.),u=lerp(-.87,.87,t);
				pts.add(shell.at(u,-.17+.31*u*u));rr[k]=width*(.24+.76*Math.sin(Math.PI*t));
			}
			addTube(m,pts,rr,5,false,edge,edge);
		}
	}

	/** Limbal ring, two radial pigment beds, irregular collarette, pupil and two wet catchlights. */
	static void iris(Mesh m, Patch shell, double rx, double ry, double pupilX, double pupilY, int dark, int light) {
		int slices = 64, rows = 12, start = m.pos.size();
		for (int j=0; j<=rows; j++) for (int i=0; i<slices; i++) {
			double r = (double)j/rows, a = TAU*i/slices, x = r*Math.cos(a), y = r*Math.sin(a);
			double u=rx*x, w=ry*y;
			V n = shell.at(u+.0001,w).sub(shell.at(u-.0001,w)).cross(shell.at(u,w+.0001).sub(shell.at(u,w-.0001))).norm();
			if (n.z()<0) n=n.mul(-1);
			double rays = wave(i*19./slices + .16*Math.sin(a*7+r*3))*.62 + wave(i*9./slices-r*.8)*.38;
			int color = blend(dark,light,.18 + .75*rays - .12*r);
			color = blend(color,0x121d29,.88*smoothstep(.83,1,r));
			double pupil = Math.hypot(x/pupilX,y/pupilY);
			color = blend(color,light,.45*(1-smoothstep(.04,.32,Math.abs(pupil-1.13))));
			color = blend(color,0x121421,1-smoothstep(.86,1.04,pupil));
			color = blend(color,0xfff8dc,1-smoothstep(.10,.20,Math.hypot(x+.38,(y-.38)*1.13)));
			color = blend(color,0xdff8ff,.8*(1-smoothstep(.04,.13,Math.hypot(x-.36,y+.28))));
			m.add(shell.at(u,w),n,color,0);
		}
		for (int j=0;j<rows;j++) for (int i=0;i<slices;i++) {
			int a=start+j*slices+i,b=start+j*slices+(i+1)%slices;
			m.quad(a,a+slices,b+slices,j==0 ? b+slices : b);
		}
	}

	static V between(V a,V b,double t) { return a.add(b.sub(a).mul(t)); }
	static V bezier(V a,V b,V c,double t) { return between(between(a,b,t),between(b,c,t),t); }
	/** Project a swept, cambered leaf/stitch onto the surface; the edges, midrib and tips have different normals. */
	static void relief(Mesh m, Sdf surface, V ray, V a, V b, V c, double width, double height, int edge, int ridge) {
		int steps=12;
		List<V> centers=new ArrayList<>(), normals=new ArrayList<>();
		for (int i=0;i<=steps;i++) {
			V p=hitSurface(surface,bezier(a,b,c,(double)i/steps),ray,1.2);
			if (p==null) continue;
			centers.add(p); normals.add(gradient(surface,p,.0008).norm());
		}
		if (centers.size()<3) return;
		int start=m.pos.size();
		for (int i=0;i<centers.size();i++) {
			double t=(double)i/(centers.size()-1), taper=.06+.94*Math.pow(Math.sin(Math.PI*t),.72);
			V p=centers.get(i), n=normals.get(i), tangent=centers.get(Math.min(i+1,centers.size()-1)).sub(centers.get(Math.max(0,i-1))).norm();
			V across=n.cross(tangent).norm();
			for (int j=-2;j<=2;j++) {
				double u=j*.5, dome=1-Math.abs(u);
				V q=p.add(across.mul(width*taper*u));
				V normal=gradient(surface,q,.0007).norm();
				q=q.sub(normal.mul(surface.at(q))).add(normal.mul(height*(.10+.90*dome)*taper));
				m.add(q,normal.add(across.mul(Math.signum(u)*height/width*.8)).norm(),blend(edge,ridge,dome*(.7+.3*t)),0);
			}
		}
		gridQuads(m,start,centers.size()-1,4);
	}

	static void cable(Mesh m, List<V> points, double radius, int color) {
		double[] radii=new double[points.size()]; Arrays.fill(radii,radius);
		addTube(m,points,radii,6,false,color,color);
	}
	static void ring(Mesh m,V c,V axis,double r,double gauge,int color) { addTorus(m,c,axis,r,gauge,20,6,color); }
	static void bezel(Mesh m,V c,V n,double r,int frame,int stone) {
		// A solid, inset cabochon with a foil seat and a raised rolled edge.
		addOrientedEllipsoid(m,c,n,0,v(r,r*.34,r),frame);
		addOrientedEllipsoid(m,c.add(n.mul(r*.19)),n,0,v(r*.73,r*.39,r*.73),stone);
		ring(m,c.add(n.mul(r*.17)),n,r*.83,r*.11,frame);
	}
	static void faceLeaf(Mesh m,Sdf sdf,double z,double x0,double y0,double x1,double y1,double x2,double y2,
	                     double w,double h,int edge,int mid) {
		relief(m,sdf,Z.mul(-1),v(x0,y0,z),v(x1,y1,z),v(x2,y2,z),w,h,edge,mid);
	}
	static void sideLeaf(Mesh m,Sdf sdf,int s,double x,double y0,double z0,double y1,double z1,double y2,double z2,
	                     double w,double h,int edge,int mid) {
		relief(m,sdf,X.mul(-s),v(s*x,y0,z0),v(s*x,y1,z1),v(s*x,y2,z2),w,h,edge,mid);
	}
	static void onSkin(Mesh m,Sdf sdf,V origin,V dir,double size,int seat,int color) {
		V p=hitSurface(sdf,origin,dir,1.2);
		if (p==null) return;
		V n=gradient(sdf,p,.001).norm();
		addOrientedEllipsoid(m,p,n,0,v(size,size*.24,size),seat);
		addOrientedEllipsoid(m,p.add(n.mul(size*.12)),n,0,v(size*.58,size*.29,size*.58),color);
	}

	// ---------------- Eleven distinct sets of authored landmarks (all distances in original OBJ coordinates)
	static final int JADE=0x57a89e, PEARL=0xb9ebe0, GRAPHITE=0x243a48, COPPER=0xdb9155, OCHRE=0xb07332;
	static void alien(Mesh m,String g,int side,FingerSpec f) {
		if (g.equals("head")) for (int s : new int[]{-1,1}) {
			// A dark tidal iris beneath the big black wet lens, not an extra sphere in front of the eyelid.
			iris(m,(u,w)->Alien.eyePoint(s,u,w,1.007),.52,.70,.42,.66,0x173547,0x81c3bc);
			for (int k=0;k<3;k++) {
				faceLeaf(m,Alien::skull,.32,s*(.040+k*.010),1.964-k*.011,s*(.110+k*.014),1.931-k*.007,
					s*(.151+k*.012),1.874-k*.008,.0038,.0027,0x647e7a,0xbacbc0);
				for (int j=0;j<=k;j++) onSkin(m,Alien::skull,v(s*(.145+j*.010),1.768+k*.012,.34),Z.mul(-1),.004+j*.0007,0x506e72,PEARL);
			}
		} else if (g.endsWith("_arm")) {
			Sdf skin=p->Alien.armShape(p,side), palm=p->Alien.palmShape(p,side);
			for (int j=-1;j<=1;j++) {
				sideLeaf(m,palm,side,.36,.776,.047+j*.006,.751,.052+j*.013,.716,.056+j*.016,
					.0026,.0017,0x667f7a,0xb2c5ac);
			}
			for (int k=0;k<3;k++) {
				double z=-.010+k*.012;
				sideLeaf(m,skin,side,.36,.836,.045+z,.975,.016+z,1.067,.004+z,.0026,.0018,0x577377,0xb1c9b4);
				onSkin(m,skin,v(side*.36,.914+k*.020,.027+z),X.mul(-side),.0048,0x43646c,PEARL);
			}
		} else if (f!=null) {
			for (int j=0;j<3;j++) {
				V p=between(f.base(),f.tip(),.39+j*.077).add(v(side*.0062,0,0));
				addOrientedEllipsoid(m,p,X.mul(side),0,v(.004,.0023,.0021),j==0?JADE:0x829a8b);
			}
			return; // these knuckle specs have *already* received the shoulder shift
		}
		Alien.hunch(g,m);
	}

	static void robot(Mesh m,String g,int s,FingerSpec f,boolean fp) {
		if (g.equals("head")) {
			// Follow the recessed visor's rounded rectangle including its corners, not just four flat bars.
			List<V> gasket=new ArrayList<>();
			for (int k=0;k<=80;k++) {
				double a=TAU*k/80, cx=Math.cos(a),sy=Math.sin(a);
				V p=hitSurface(Robot::head,v(.139*Math.copySign(Math.pow(Math.abs(cx),.43),cx),1.736+.049*Math.copySign(Math.pow(Math.abs(sy),.43),sy),.26),Z.mul(-1),.22);
				if(p!=null) gasket.add(p.add(v(0,0,.001)));
			}
			cable(m,gasket,.0034,0xa38c65);
			for (int side : new int[]{-1,1}) {
				V eye=Robot.EYE.withX(side*Robot.EYE.x());
				iris(m,lens(eye,Robot.EYE_R,Z,1.034),.86,.79,.26,.73,0x147588,0xc9fff8);
				// A machined bezel on each temple and short enamel bars within the visor's recess.
				bezel(m,v(side*.205,1.66,-.060),X.mul(side),.024,COPPER,GRAPHITE);
				for (int k=0;k<4;k++) {
					double x=side*(.094+k*.008);
					V hit=hitSurface(Robot::head,v(x,1.737,.23),Z.mul(-1),.2);
					if(hit!=null) addBox(m,hit.add(v(0,0,.0014)),v(.0023,.010-.0018*k,.0024),k==0?0xa1ffec:0x439f9e);
				}
				faceLeaf(m,Robot::head,.25,side*.009,1.790,side*.081,1.792,side*.141,1.777,.0034,.0028,GRAPHITE,COPPER);
			}
		} else if (g.equals("jaw")) {
			for (int k=-4;k<=4;k++) faceLeaf(m,Robot::head,.25,k*.014-.004,1.587,k*.014,1.578,k*.014+.004,1.568,
				.0026,.002,0x314651,0x626f76);
		} else if (g.endsWith("_arm")) {
			double x=s*.272;
			// An instrument in the actual recessed forearm panel: a stepped bed, copper seals, graduated slats.
			addBevelBox(m,v(x,.919,.071),X,Y,Z,v(.024,.066,.003),.002,GRAPHITE,COPPER);
			for (int j=0;j<7;j++) {
				addBox(m,v(x+s*.003,.866+.016*j,.076),v(.012+.003*(j%3),.0027,.0017),j==5?0xffb65b:0x66e4d3);
			}
			for (int j=-1;j<=1;j+=2) ring(m,v(x,1.214+j*.039,0),Y,.042,.0026,COPPER);
			bezel(m,v(s*.302,.730,.035),X.mul(s),.018,COPPER,0x365965);
		} else if (f!=null) {
			boolean thumb=g.endsWith("thumb");
			V k=thumb?v(s*.25,.672,.107):v(f.base().x()+s*(g.endsWith("index")?-.002:g.endsWith("little")?.002:0),
				.688-.055*(g.endsWith("middle")?1.08:1),.077);
			V axis=f.tip().sub(k).norm();
			for (int j=0;j<(fp?3:2);j++) {
				double t=.42+j*.18;
				ring(m,between(k,f.tip(),t),axis,(thumb?.0095:.0098)*lerp(.91,.74,t),.00135,j==0?COPPER:0x547580);
			}
		}
	}

	static void frog(Mesh m,String g,int side,FingerSpec f) {
		if (g.equals("head")) for (int s:new int[]{-1,1}) {
			V eye=Frog.EYE_L.withX(s*Frog.EYE_L.x()).add(v(0,.004,.01));
			iris(m,lens(eye,v(.058,.056,.058),v(s*.08,.05,1),1.026),.55,.54,.81,.25,0x6a4419,0xffdb52);
			// The cheek ocelli have a dark basal ring and a lemon center; follow the rounded smile but don't cross it.
			for (int j=0;j<7;j++) {
				double x=.087+.015*j, y=1.292+.017*Math.sin(j*.55);
				onSkin(m,Frog::skull,v(s*x,y,.39),Z.mul(-1),.0052+.0017*(j%3),0x427436,0xecd763);
			}
			sideLeaf(m,Frog::skull,s,.34,1.343,.112,1.358,.001,1.329,-.115,.009,.003,0x46762d,0xc1d259);
		} else if (g.endsWith("_arm")) {
			V palm=v(side*.212,.705,.115); V r=v(.035,.03,.03);
			Sdf skin=p->ellipsoid(p,palm,r);
			for (int j=-1;j<=1;j++) onSkin(m,skin,v(side*(.212+j*.014),.708+.005*(1-Math.abs(j)),.21),Z.mul(-1),.0058,0x53732a,0xf0df75);
		} else if (f!=null) {
			// Round adhesive discs curl WITH their corresponding pad, not with the static wrist.
			V n=v(0,-.36,1).norm(), c=f.tip().add(n.mul(.0115));
			ring(m,c,n,.0072,.0018,0xc4ca75);
			addOrientedEllipsoid(m,c.add(n.mul(.0018)),n,0,v(.0048,.002,.0048),0x9ca859);
		}
	}

	static void burger(Mesh m,String g,int side,FingerSpec f) {
		if (g.equals("jaw")) {
			// Short, scored arcs in the baked skin, with a dark toasted edge and a golden crumb core.
			for (int s:new int[]{-1,1}) {
				iris(m,lens(v(s*.115,1.07,.325),v(.05,.088,.075),v(-s*.14,-.15,1),1.045),.49,.48,.64,.74,0x693e25,0xe9ab58);
				for (int j=0;j<3;j++) {
					double x=s*(.175+j*.054);
					relief(m,Burger::topBun,Y.mul(-1),v(x-.020,1.34,.116),v(x+.024,1.34,.151),v(x+.032,1.34,.205),
						.009,.0045,0xaa572b,0xffca7d);
				}
			}
		} else if (g.endsWith("_arm")) {
			// Diner uniform: red double welt around the rolled cream cuff and three embroidered glove tucks.
			V p=v(side*.53,.445,.095);
			ring(m,v(side*.527,.501,.078),Y,.046,.0027,0xbe4441);
			ring(m,v(side*.527,.482,.080),Y,.0385,.0021,0xd78a70);
			Sdf palm=q->ellipsoid(q,p,v(.035,.05,.045));
			for (int j=-1;j<=1;j++) sideLeaf(m,palm,side,.62,.470,.095+j*.014,.453,.096+j*.014,.433,.096+j*.019,
				.0025,.0018,0xa97368,0xdcafa1);
		} else if(f!=null) {
			// Seams hug the distal curved tube, *not* the straight rig axis (especially important on the thumb).
			boolean thumb=g.endsWith("thumb"); V a=f.base(), b=thumb?v(side*.475,.43,.13):v(side*.535,.39,a.z()+.008),
				c=thumb?v(side*.465,.415,.135):v(side*.53,.37,a.z()+.012);
			for (int j=0;j<2;j++) {
				double t=.38+j*.29;
				V p=catmullRom(a,b,c,c,t), axis=catmullRom(a,b,c,c,t+.001).sub(catmullRom(a,b,c,c,t-.001)).norm();
				ring(m,p,axis,(thumb?.013:.014)-.001*t,.00095,0xd2b6a8);
			}
		}
	}

	static void penguin(Mesh m,String g,int s,FingerSpec f) {
		if (g.equals("head")) for (int side:new int[]{-1,1}) {
			V eye=Penguin.EYE.withX(side*Penguin.EYE.x());
			iris(m,lens(eye,Penguin.EYE_R,v(side*-.05,-.06,1),1.025),.62,.62,.50,.67,0x54381e,0xe5a353);
			for (int j=0;j<6;j++) {
				double z=.113-j*.030;
				sideLeaf(m,Penguin::head,side,.37,1.423,z,1.401,z-.009,1.358+j*.002,z-.039,.014,.005,0x182235,0x687a8c);
				sideLeaf(m,Penguin::head,side,.37,1.345,z,1.318,z-.010,1.271+j*.002,z-.042,.015,.004,0x242b3c,0x536479);
			}
		} else if (g.equals("body")) {
			// Feather tracts part at the keel, fan out over the convex breast and taper away toward the belly.
			// Vary spacing and inclination down the tract rather than tiling a rectangular patch of feathers.
			for (int row=0;row<7;row++) {
				int spread=new int[]{2,3,4,4,3,2,1}[row];
				for(int k=-spread;k<=spread;k++) {
					double x=k*.040 + .008*Math.sin(5*row+k),y=1.083-.079*row-.20*Math.abs(x)+.011*Math.sin(2*k+row);
					double w=.013+.004*Math.cos(k+row), lean=.018*Math.signum(x)+.006*Math.sin(row);
					faceLeaf(m,Penguin::body,.42,x,y,x+.30*lean,y-.030,x+lean,y-.072+.012*Math.sin(row+k),w,.0025,0xdbdcd3,0xf7f6ec);
				}
			}
		} else if (g.endsWith("_arm")) {
			Sdf field=p->Penguin.flipper(p,s);
			for (int j=0;j<4;j++) for (int k=-1;k<=1;k++) {
				double y=.985-.088*j,z=-.004+j*.009+k*.021;
				sideLeaf(m,field,s,.44,y,z,y-.057,z+.006,y-.130,z+.004,.014,.004,
					0x142236,k==0?0x657e9a:0x4e6178);
			}
		} else if(f!=null) {
			int k=g.endsWith("index")?1:g.endsWith("little")?-1:0;
			Sdf field=p->Penguin.feather(p,s,k); V a=f.base(), b=f.tip();
			sideLeaf(m,field,s,.43,a.y(),a.z(),(a.y()+b.y())*.5,(a.z()+b.z())*.5,b.y()+.005,b.z(),
				.009,.0026,0x26354a,0x8496a6);
		}
	}

	static void sponge(Mesh m,String g,int s,FingerSpec f) {
		if (g.equals("head")) for (int side:new int[]{-1,1}) {
			iris(m,lens(SpongeBob.EYE.withX(side*SpongeBob.EYE.x()),SpongeBob.EYE_R,v(0,-.02,1),1.024),.58,.58,.52,.53,0x154987,0x6ce6fc);
			// Clustered little amber cells around (not across) the existing dimples and nose.
			for(int j=0;j<7;j++) {
				double a=j*2.39, r=.008+.006*Math.sqrt(j);
				onSkin(m,SpongeBob::sponge,v(side*(.278+r*Math.cos(a)),.968+r*Math.sin(a),.27),Z.mul(-1),
					.0036+.0014*(j%3),0xe7a125,0xbd7c1b);
			}
		} else if (g.equals("body")) {
			for(int side:new int[]{-1,1}) {
				faceLeaf(m,SpongeBob::body,.23,side*.27,.431,side*.254,.397,side*.205,.385,.0035,.0024,0x794925,0xe9b785);
				for(int j=0;j<8;j++) {
					double x=side*(.032+j*.030);
					faceLeaf(m,SpongeBob::body,.23,x,.348,x+side*.005,.349,x+side*.011,.348,.0018,.0016,0xad7b50,0xffcc87);
				}
			}
		} else if (g.endsWith("_arm")) {
			V p=SpongeBob.palm(s); Sdf skin=q->ellipsoid(q,p,v(.03,.038,.026));
			for(int j=0;j<5;j++) sideLeaf(m,skin,s,.55,p.y()+.018-j*.007,p.z()-.013,p.y()+.009-j*.007,p.z(),p.y()+.011-j*.007,p.z()+.012,
				.0012,.0012,0xd1962f,0xf0c759);
			V axis=v(s,-.15,0).norm();
			ring(m,v(s*.372,.52,0).sub(axis.mul(.010)),axis,.0535,.0019,0xa8c2c5);
		} else if(f!=null) {
			boolean thumb=g.endsWith("thumb");V a=f.base(), palm=SpongeBob.palm(s),
				b=thumb?palm.add(v(-s*.03,-.025,.03)):v(palm.x()+s*.004,palm.y()-.05,a.z()+.004),
				c=thumb?palm.add(v(-s*.034,-.04,.032)):v(palm.x(),palm.y()-.072,a.z()+.008);
			for (int j=0;j<2;j++) {
				double t=.63+.23*j, r=thumb?lerp(.0102,.0097,t):lerp(.0108,.0102,t);
				V p=catmullRom(a,a,b,c,t), axis=catmullRom(a,a,b,c,t+.001).sub(catmullRom(a,a,b,c,t-.001)).norm();
				V across=X.mul(s).sub(axis.mul(s*axis.x())).norm(), tangent=axis.cross(across);
				List<V> fold=new ArrayList<>();
				for(int k=-3;k<=3;k++) { double angle=k*.27; fold.add(p.add(across.mul(r*Math.cos(angle))).add(tangent.mul(r*Math.sin(angle)))); }
				cable(m,fold,.00080,0xdfad3d);
			}
		}
	}

	static void skinny(Mesh m,String g,int side,FingerSpec f) {
		if (g.equals("head")) for (int s:new int[]{-1,1}) {
			V eye=SkinnyAlien.EYE.withX(s*SkinnyAlien.EYE.x());
			iris(m,lens(eye,v(.017,.013,.012),v(-s*.10,0,1),1.055),.69,.76,.30,.77,0x613c21,0xffb348);
			// Cranial flutes branch from the temple and sweep over the crown into the long occiput.
			for (int j=0;j<4;j++) {
				double z=.061-.036*j;
				sideLeaf(m,SkinnyAlien::skull,s,.23,2.063,z,2.117,z-.022,2.136,z-.068,.0065,.0036,0x8f603a,0xe9c983);
			}
			Sdf neck=SkinnyAlien::neck;
			sideLeaf(m,neck,s,.20,1.668,.001,1.800,-.019,1.918,-.027,.0045,.0025,0x926944,0xe1bc7b);
		} else if (g.endsWith("_arm")) {
			Sdf field=p->SkinnyAlien.arm(p,side), hand=p->SkinnyAlien.palmShape(p,side);
			V palm=SkinnyAlien.palm(side);
			for (int j=0;j<4;j++) {
				double dz=-.022+j*.0145;
				sideLeaf(m,hand,side,.33,.789,palm.z()+dz*.42-.009,.748,palm.z()+dz*.78,.719,palm.z()+dz,
					.0025,.0022,0x94673e,0xeac692);
			}
			for (int j=-1;j<=1;j++) {
				double z=j*.008;
				sideLeaf(m,field,side,.33,.825,.007+z,.967,-.003+z,1.115,-.026+z,.0033,.0019,0x895832,0xe0ba78);
			}
		} else if(f!=null) {
			// Three small transverse joint folds; the long dark nail and tendon tips remain those of the native SDF digit.
			for (int j=0;j<3;j++) {
				V p=between(f.base(),f.tip(),.37+j*.07).add(v(side*.0062,0,-.002));
				addOrientedEllipsoid(m,p,X.mul(side),0,v(.0047,.0018,.0013),j==1?0x9b673e:0xcca16b);
			}
		}
	}

	static void studMarks(Mesh m,String[] rows,double left,int from,int to,V eye) {
		for(int row=from;row<to;row++) for(int i=0;i<rows[row].length();i++) {
			if(!SixSeven.filled(rows,i,row)) continue;
			double c=SixSeven.C;
			V p=v(left+(i+.5)*c,SixSeven.BOTTOM+(rows.length-row-.5)*c,SixSeven.DEPTH+.19*c);
			if (Math.hypot((p.x()-eye.x())/(SixSeven.EYE_R.x()+.2*c),(p.y()-eye.y())/(SixSeven.EYE_R.y()+.2*c))<=1) continue;
			// Retain the injection-molded flat cap and square brick face; only the circular counterbore is raised.
			ring(m,p,Z,.0101,.00135,0x2963a6);
			addBox(m,p.add(v(0,0,.0009)),v(.0039,.0011,.0007),0x80baff);
		}
	}
	static void bricks(Mesh m,String g,int s,FingerSpec f,boolean fp) {
		if(g.equals("head")) {
			studMarks(m,SixSeven.SIX,SixSeven.SIX_LEFT,0,SixSeven.SIX.length,SixSeven.SIX_EYE);
			studMarks(m,SixSeven.SEVEN,SixSeven.SEVEN_LEFT,2,SixSeven.SEVEN.length,SixSeven.SEVEN_EYE);
			for(V eye:List.of(SixSeven.SIX_EYE,SixSeven.SEVEN_EYE)) {
				V gaze=v(eye.x()<0?.06:-.06,-.08,1);
				iris(m,lens(eye,SixSeven.EYE_R,gaze,1.033),.53,.53,.74,.74,0x224986,0x88cdf0);
				for(int j=0;j<12;j++) {
					double a=TAU*(j+.5)/12;
					V p=eye.add(v(Math.cos(a)*.091,Math.sin(a)*.091,.010));
					addSphere(m,p,.0028,0x8fbde0);
				}
			}
		} else if(g.equals("jaw")) studMarks(m,SixSeven.SEVEN,SixSeven.SEVEN_LEFT,0,2,SixSeven.SEVEN_EYE);
		else if(g.endsWith("_arm")) {
			V shoulder=s<0?SixSeven.RIGHT_SHOULDER:SixSeven.LEFT_SHOULDER;
			double ax=shoulder.x()+s*.045;
			// Side pivot on a square elbow, and pale-blue recessed fluting down the *flat* forearm.
			bezel(m,v(ax+s*.049,shoulder.y()-.215,.004),X.mul(s),.016,0x82bfe4,0x284f83);
			for(int j=-1;j<=1;j++) {
				addBevelBox(m,v(ax+s*.01+j*.012,shoulder.y()-.30,.042),X,Y,Z,v(.0027,.048,.0018),.001,0x63a8e5,0x285b98);
			}
			V p=SixSeven.palm(s).add(v(s*.034,0,0));
			bezel(m,p,X.mul(s),.0215,0x93bace,0xf0ead4);
			if(fp) for(int j=-1;j<=1;j+=2) addCylinderSides(m,p.add(v(s*.001,j*.028,.018)),X.mul(s),.0032,.0017,6,0xaac6ce);
		} else if(f!=null) {
			boolean thumb=g.endsWith("thumb"); V axis=X.mul(s);
			V p=between(f.base(),f.tip(),.5).add(axis.mul(thumb?.012:.026));
			addCylinderSides(m,p.sub(axis.mul(.002)),axis,thumb?.007:.008,.0034,fp?16:12,0x7396ad);
			addCylinderSides(m,p.add(axis.mul(.0014)),axis,.0058,.0018,fp?16:12,0xc8e0e6);
			addBox(m,p.add(axis.mul(.0033)),v(.0007,.001,.0032),0x667f94);
		}
	}

	static final int GOLD=0xdbaa53, GOLD_HI=0xf4d894, BLUE_STONE=0x2b7899;
	/** Following the actual turned crown (including the bases of its eight points) prevents a fixed-radius
	 * torus from diving into the ivory and emerging again as disconnected gold flecks. */
	static void crownBand(Mesh m,double y,double waveHeight,double width,int edge,int ridge) {
		int count=160,start=m.pos.size();
		for(int i=0;i<=count;i++) {
			double a=TAU*i/count;V radial=v(Math.sin(a),0,Math.cos(a));
			for(int j=-1;j<=1;j++) {
				double h=y+waveHeight*Math.cos(8*a)+width*j;
				V p=hitSurface(WhiteQueen::crown,radial.mul(.35).add(Y.mul(h)),radial.mul(-1),.30);
				if(p==null) throw new IllegalStateException("Unseated crown band");
				V n=gradient(WhiteQueen::crown,p,.0007).norm();
				m.add(p.add(n.mul(j==0?.0028:.0007)),n.add(Y.mul(j*.28)).norm(),j==0?ridge:edge,0);
			}
		}
		gridQuads(m,start,count,2);
	}
	static void queen(Mesh m,String g,int s,FingerSpec f) {
		if(g.equals("head")) {
			for(int j=0;j<8;j++) {
				double a=TAU*(j+.5)/8; V n=v(Math.sin(a),0,Math.cos(a));
				V hit=hitSurface(WhiteQueen::crown,n.mul(.33).add(v(0,1.539,0)),n.mul(-1),.22);
				if(hit!=null) {
					// Faceted sapphire lozenge in a warm gold leaf setting on each interval between the eight points.
					V t=Y.cross(n); addOrientedEllipsoid(m,hit,n,0,v(.025,.007,.021),GOLD);
					V center=hit.add(n.mul(.006)); int base=m.pos.size();
					V[] q={center.add(Y.mul(.0195)),center.add(t.mul(.0155)),center.sub(Y.mul(.0195)),center.sub(t.mul(.0155))};
					for(int k=0;k<4;k++) {
						V tip=center.add(n.mul(.0065)),normal=q[(k+1)%4].sub(q[k]).cross(tip.sub(q[k])).norm();
						if(normal.dot(n)<0) normal=normal.mul(-1);
						int col=new int[]{0x9de3e1,0x328ab1,0x1d547b,0x57bacc}[k];
						m.add(q[k],normal,col,0);m.add(q[(k+1)%4],normal,col,0);m.add(tip,normal,col,0);
						int b=base+3*k;m.quad(b,b+1,b+2,b+2);
					}
				}
			}
			crownBand(m,1.504,0,.0055,0xae7e3e,GOLD_HI);
			crownBand(m,1.524,.007,.0028,0xb4813f,GOLD);
			for(int k=0;k<8;k++) {
				double a=TAU*k/8;V radial=v(Math.sin(a),0,Math.cos(a)),tip=radial.mul(.254).add(Y.mul(1.648));
				ring(m,tip,Y,.026,.0023,GOLD);
			}
			ring(m,v(0,1.783,0),Y,.070,.0024,GOLD);
			for(int side:new int[]{-1,1}) {
				V eye=WhiteQueen.EYE.withX(side*WhiteQueen.EYE.x());
				iris(m,lens(eye,WhiteQueen.EYE_R,v(-side*.08,.02,1),1.035),.70,.70,.51,.55,0x243969,0x7abdcf);
			}
		} else if(g.endsWith("_arm") || g.equals("middle_finger")) {
			V wrist=v(s*.194,.544,.043);
			for(int k:new int[]{-1,1}) ring(m,wrist.add(v(0,k*.010,0)),Y,.0218,.0021,GOLD);
			bezel(m,wrist.add(v(s*.024,0,0)),X.mul(s),.0095,GOLD,BLUE_STONE);
			Sdf arm=p->WhiteQueen.arm(p,s);
			for(int j=-1;j<=1;j++) sideLeaf(m,arm,s,.31,.816,.014+j*.012,.899,.004+j*.014,1.005,-.002+j*.022,
				.0024,.0018,0xba9e73,0xf4dead);
		} else if(f!=null) {
			V axis=f.tip().sub(f.base()).norm();
			if(g.endsWith("ring")) {
				V c=between(f.base(),f.tip(),.23);
				ring(m,c,axis,.0068,.0015,GOLD); bezel(m,c.add(v(.0068,0,0)),X,.0032,GOLD,BLUE_STONE);
			}
			V k=between(f.base(),f.tip(),.43).add(v(s*.0051,0,0));
			addOrientedEllipsoid(m,k,X.mul(s),0,v(.0034,.0015,.0013),0xc5aba1);
		}
	}

	static void wolf(Mesh m,String g,int s,FingerSpec f,boolean fp) {
		if(g.equals("glow_head")) for(int side:new int[]{-1,1}) {
			Patch eye=lens(v(0,0,0),BlackWolf.EYE_R,Z,1.068);
			iris(m,(u,w)->{
				V p=rotZ(eye.at(u,w),BlackWolf.EYE_TILT).add(BlackWolf.EYE);
				return p.withX(side*p.x());
			},.80,.83,.26,.82,0x189da8,0xc3ffff);
		} else if(g.equals("head")) for(int side:new int[]{-1,1}) {
			// Layer slate guard hairs from the cheeks toward the ears. A few longer vibrissae break the silhouette.
			for(int row=0;row<2;row++) for(int k=0;k<6;k++) {
				double z=.920-.037*k,y=1.433-.040*row+.010*Math.sin(k);
				sideLeaf(m,BlackWolf::skull,side,.29,y,z,y-.017,z-.045,y-.050,z-.082,.013,.008,0x1d2533,0x77879b);
			}
			for(int k=0;k<6;k++) {
				double z=1.087+.016*k,y=1.351+.010*(k%2);
				V root=hitSurface(BlackWolf::skull,v(side*.17,y,z),X.mul(-side),.23);
				if(root==null) continue;
				addOrientedEllipsoid(m,root,X.mul(side),0,v(.004,.002,.004),0x1d2834);
				V end=root.add(v(side*(.052+.008*(k%3)),.012-.013*(k%3),-.067+.012*k));
				addTube(m,path(root,between(root,end,.44).add(v(0,.005,0)),end),radii(.0017,.0013,.00038),5,false,0x90949d,0x90949d);
			}
		} else if(g.equals("jaw")) for(int side:new int[]{-1,1}) {
			for(int k=0;k<4;k++) {
				double z=.997-.026*k;
				sideLeaf(m,BlackWolf::lowerJaw,side,.20,1.259,z,1.239,z-.021,1.219,z-.037,.009,.005,0x26303f,0x687988);
			}
		} else if(g.endsWith("_arm") || g.equals("middle_finger")) {
			Sdf skin=p->BlackWolf.frontLeg(p,s);
			V paw=v(s*.15,.05,.470);
			Sdf dorsal=p->ellipsoid(p,paw,v(.055,.035,.06));
			for(int j=-2;j<=2;j++) {
				double x=paw.x()+.012*j;
				relief(m,dorsal,Y.mul(-1),v(x,.14,.461),v(x+.002*j,.14,.481),v(x+.004*j,.14,.506-.002*Math.abs(j)),
					.0052,.0026,0x2c3745,0x70808b);
			}
			for(int k=0;k<(fp?10:7);k++) {
				double t=k/(fp?9.:6.),y=.88-.60*t,z=.378+.035*t-.030*Math.sin(Math.PI*t);
				for(int j=-1;j<=1;j++) sideLeaf(m,skin,s,.34,y,z+.021*j,y-.035,z+.021*j-.008,y-.075,z+.021*j-.023,
					.010-.004*t,.006-.002*t,0x202b39,0x65778c);
			}
		} else if(f!=null) {
			// No glove, humanoid knuckle, or extra finger: retain the four padded toes and the high medial dewclaw.
			boolean dew=g.endsWith("thumb");
			V c=dew ? f.base().add(v(0,-.015,.006)) : f.base().add(v(0,-.006,.02));
			V r=dew?v(.012,.016,.012):v(.019,.017,.022);
			Sdf toe=p->ellipsoid(p,c,r);
			for(int k=-1;k<=1;k++) {
				double x=c.x()+.005*k;
				relief(m,toe,Y.mul(-1),v(x,.18,c.z()-.009),v(x,.18,c.z()+.001),v(x+.001*k,.18,c.z()+.012),
					.0028,.002,0x344454,0x72818a);
			}
		}
	}

	/** An underglaze band following the eccentric, flared profile of the pan, not a floating horizontal torus. */
	static void glaze(Mesh m,double y,double amplitude,double halfWidth,int lobes,int col) {
		int count=192, start=m.pos.size();
		for(int k=0;k<=count;k++) {
			double a=TAU*k/count;
			for(int j=-1;j<=1;j++) {
				double h=y+amplitude*Math.cos(lobes*a)+j*halfWidth;
				double t=clamp01((h-.612)/(.693-.612));
				V n=v(Math.cos(a)/.414,-.31,Math.sin(a)/.516).norm();
				m.add(v(lerp(.407,.418,t)*Math.cos(a),h,.095+lerp(.510,.522,t)*Math.sin(a)).add(n.mul(.0011)),n,
					j==0?col:blend(col,0xb2cfdd,.34),0);
			}
		}
		gridQuads(m,start,count,2);
	}
	/** At the clipped temple the outer cap and its underside meet in one surface-net cell. The averaged
	 * shading normal can wind a rim quad inside out. On a closed surface each edge must balance, even
	 * where four faces meet. Reverse an isolated quad only if doing so balances all four of its edges. */
	static void orientHairCap(Mesh head) {
		record Edge(int from, int to) {}
		var hair = head.quads.stream().filter(q -> head.material.get(q[0]) == SkibidiToilet.HAIR).toList();
		Map<Edge, Integer> uses = new HashMap<>();
		for (int[] q : hair) for (int i = 0; i < 4; i++) {
			uses.merge(new Edge(q[i], q[(i+1)%4]), 1, Integer::sum);
		}
		for (int[] q : hair) {
			boolean inverted = true;
			for (int i = 0; i < 4; i++) {
				int a = q[i], b = q[(i+1)%4];
				if (uses.get(new Edge(a,b)) - uses.getOrDefault(new Edge(b,a), 0) != 2) {
					inverted = false;
					break;
				}
			}
			if (inverted) { int b = q[1]; q[1] = q[3]; q[3] = b; } // keep the original 0–2 diagonal
		}
	}

	static void porcelain(Mesh m,String g,int s,FingerSpec f,boolean fp) {
		if(g.equals("head")) {
			// Combed locks have a buried dark edge and a warm raised ridge; they conform to the swept hair cap.
			for(int j=-7;j<=7;j++) {
				double x=j*.027,y=1.913-.026*Math.abs(j/7.);
				faceLeaf(m,SkibidiToilet::hair,.40,x,y,x-.039,1.954,x-.053,1.987-.044*Math.abs(j/7.),.009,.005,0x553022,0xb07b53);
			}
			for(int side:new int[]{-1,1}) {
				V gaze=v(.26*side,.04,1).norm(), center=SkibidiToilet.eyePoint(side,-.075*side,.036,.001);
				V horizontal=Y.cross(gaze).norm(),vertical=gaze.cross(horizontal);
				iris(m,(u,w)->center.add(horizontal.mul(.026*u)).add(vertical.mul(.025*w))
					.add(gaze.mul(.0093*Math.sqrt(1-u*u-w*w))),.95,.95,.57,.59,0x315650,0xaac7a3);
				for(int j=0;j<6;j++) {
					double z=.14-j*.039;
					sideLeaf(m,SkibidiToilet::hair,side,.37,1.827+.031*Math.cos(j*.6),z,1.853,z-.028,1.891,z-.061,.012,.005,0x522f24,0x966747);
				}
			}
		} else if(g.equals("body")) {
			glaze(m,.682,0,.0032,0,0x2e5688); glaze(m,.668,0,.0016,0,0x578ba2);
			glaze(m,.643,.012,.0029,24,0x406f98); glaze(m,.643,-.012,.0029,24,0x406f98);
			glaze(m,.620,0,.0028,0,0x325a83);
		} else if(g.endsWith("_arm")) {
			V el=SkibidiToilet.elbowJoint(s),wr=SkibidiToilet.wrist(s),axis=wr.sub(el).norm();
			V u=X,v=axis.cross(u).norm();
			// Two counter-wound families of wire on the exposed supply hose; stop before both hex unions.
			for(int dir:new int[]{-1,1}) for(int k=0;k<3;k++) {
				List<V> wire=new ArrayList<>();
				for(int i=0;i<=32;i++) {
					double t=i/32.,a=TAU*(k/3.+dir*1.65*t),r=.0276-.0012*t+.0008*Math.sin(6*a)*dir;
					wire.add(between(el,wr,.41+.43*t).add(u.mul(r*Math.cos(a))).add(v.mul(r*Math.sin(a))));
				}
				cable(m,wire,fp?.0017:.0019,dir>0?0xbdcbd3:0x657d88);
			}
			for(double t:new double[]{.40,.85}) ring(m,between(el,wr,t),axis,.028,.0031,0xd7ac72);
		} else if(f!=null) {
			V axis=f.tip().sub(f.base()).norm();
			for(int j=0;j<(fp?3:2);j++) ring(m,between(f.base(),f.tip(),.16+.075*j),axis,.0133,.00145,j==0?0xc7a77e:0x536977);
		}
	}

	// ---------------- OBJ export. Weld seams only when color AND normal match. Collapse geometric poles to
	// triangles after decimal quantization; do not charge the render budget for zero-area rows/caps.
	record Vertex(int x,int y,int z,int r,int g,int b,int nx,int ny,int nz) {
		boolean samePoint(Vertex o) { return x==o.x && y==o.y && z==o.z; }
		static boolean collinear(Vertex a,Vertex b,Vertex c) {
			long x=b.x-a.x,y=b.y-a.y,z=b.z-a.z, u=c.x-a.x,v=c.y-a.y,w=c.z-a.z;
			return y*w==z*v && z*u==x*w && x*v==y*u;
		}
	}
	record Packed(List<Vertex> vertices, List<int[]> faces) {}
	static int quant(double a,int scale) {
		if(!Double.isFinite(a)) throw new IllegalArgumentException("Non-finite mesh attribute");
		return Math.toIntExact(Math.round(a*scale));
	}
	// Game vertex color is 8-bit. Encode the nearest channel exactly (in three decimal places); finer
	// RGB only bloats the jar. Milli-unit smooth normals retain <0.05 degrees of angular precision loss.
	static int channel(double c) { return (quant(c,255)*1000+127)/255; }
	static Packed pack(Mesh m) {
		Vertex[] vertices=new Vertex[m.pos.size()];
		for(int i=0;i<vertices.length;i++) {
			V p=m.pos.get(i), n=m.nrm.get(i).norm(); double[] c=m.color.get(i);
			vertices[i]=new Vertex(quant(p.x(),100000),quant(p.y(),100000),quant(p.z(),100000),
				channel(c[0]),channel(c[1]),channel(c[2]),quant(n.x(),1000),quant(n.y(),1000),quant(n.z(),1000));
		}
		var unique=new HashMap<Vertex,Integer>();
		List<Vertex> ordered=new ArrayList<>(); List<int[]> faces=new ArrayList<>();
		for(int[] quad:m.quads) {
			int[] ring=new int[4]; int count=0;
			for(int k:quad) {
				boolean seen=false;
				for(int j=0;j<count;j++) if(vertices[k].samePoint(vertices[ring[j]])) {seen=true;break;}
				if(!seen) ring[count++]=k;
			}
			for(int j=0;count>=3 && j<count;j++) {
				if(!Vertex.collinear(vertices[ring[(j+count-1)%count]],vertices[ring[j]],vertices[ring[(j+1)%count]])) continue;
				System.arraycopy(ring,j+1,ring,j,count-j-1);
				count--; j=-1;
			}
			if(count<3) continue;
			int[] face=new int[count];
			for(int j=0;j<count;j++) {
				Vertex v=vertices[ring[j]];
				Integer id=unique.get(v);
				if(id==null) {id=ordered.size(); unique.put(v,id); ordered.add(v);}
				face[j]=id;
			}
			faces.add(face);
		}
		return new Packed(ordered,faces);
	}

	/** Integer formatting fixes precision, separator and newlines across locales and platforms. */
	static String dec(int value,int places) {
		String s=Integer.toString(Math.abs(value));
		if(s.length()<=places) s="0".repeat(places+1-s.length())+s;
		int point=s.length()-places,end=s.length();
		while(end>point && s.charAt(end-1)=='0') end--;
		return (value<0?"-":"")+s.substring(0,point)+(end==point?"":"."+s.substring(point,end));
	}
	static final class Gzip extends GZIPOutputStream {
		Gzip(OutputStream stream) throws IOException { super(stream,64*1024); def.setLevel(Deflater.BEST_COMPRESSION); }
	}
	static void writeSidecar(Path file,Map<String,Packed> groups) throws IOException {
		Files.createDirectories(file.getParent());
		Path temp=Files.createTempFile(file.getParent(),".detail-",".tmp");
		try {
			// Java's gzip header has a zero mtime and no filename. A failed export never truncates a good resource.
			try(var out=new BufferedWriter(new OutputStreamWriter(new Gzip(Files.newOutputStream(temp)),StandardCharsets.US_ASCII),64*1024)) {
				out.write("# Ultra full replacement groups, source rest coordinates. Y up, +Z forward.\n");
				int offset=1;
				for(var entry:groups.entrySet()) {
					out.write("o "+entry.getKey()+"\n"); Packed p=entry.getValue();
					for(Vertex v:p.vertices) out.write("v "+dec(v.x,5)+" "+dec(v.y,5)+" "+dec(v.z,5)+" "+dec(v.r,3)+" "+dec(v.g,3)+" "+dec(v.b,3)+"\n");
					for(Vertex v:p.vertices) out.write("vn "+dec(v.nx,3)+" "+dec(v.ny,3)+" "+dec(v.nz,3)+"\n");
					for(int[] f:p.faces) {
						out.write("f");
						for(int i:f) {String id=Integer.toString(i+offset); out.write(" "+id+"//"+id);}
						out.write('\n');
					}
					offset+=p.vertices.size();
				}
			}
			Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING);
		} finally { Files.deleteIfExists(temp); }
	}
}
