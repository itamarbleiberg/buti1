package com.playercharacters.character;

import com.playercharacters.character.CharacterModel.Part;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.Arrays;

/** Load-time, edge-connected vertex clustering. The renderer only ever sees ordinary Parts. */
record ModelDetail(float cell, float minSteps) {
	/** A smaller scale spends more geometry on this feature (e.g. a finger or an eyelid). */
	Part simplify(Part part, float scale) {
		int count = part.vertexCount();
		if (count <= 4 * 12 || !(this.cell > 0)) {
			return part; // includes joint-only parts
		}
		Topology mesh = new Topology(part);
		int[] cluster = groups(mesh.size);
		int[] grid = new int[mesh.size * 3];
		byte[] side = new byte[mesh.size];
		float[] v = part.vertices();
		for (int i = 0; i < mesh.size; i++) {
			Island island = mesh.island(i);
			int o = mesh.first[i] * 8;
			side[i] = mesh.crease[i] ? -1 : normalSide(v, o);
			for (int axis = 0; axis < 3; axis++) {
				// Bound displacement both in model space and relative to the connected shape's own thickness.
				// A tiny tooth, cigarette or claw needs its own cross-section, not the body's grid.
				double extent = (double) island.max[axis] - island.min[axis];
				double step = Math.min(this.cell, extent / this.minSteps) * scale;
				grid[3 * i + axis] = step > 0 ? (int) Math.min(Integer.MAX_VALUE, Math.round(((double) v[o + axis] - island.min[axis]) / step)) : 0;
			}
		}
		boolean merged = false;
		for (int q = 0; q < count; q += 4) {
			for (int k = 0; k < 4; k++) {
				int ca = q + k, cb = q + ((k + 1) & 3);
				int a = mesh.vertex[ca], b = mesh.vertex[cb];
				if (a != b && !mesh.uvSeam[a] && !mesh.uvSeam[b] && side[a] == side[b]
					&& grid[3 * a] == grid[3 * b] && grid[3 * a + 1] == grid[3 * b + 1] && grid[3 * a + 2] == grid[3 * b + 2]
					&& facing(v, ca, cb) > 0.45F && similarColor(part.colors()[ca], part.colors()[cb])) {
					join(cluster, a, b);
					merged = true;
				}
			}
		}
		return merged ? mesh.emit(part, cluster) : part;
	}

	/** Prevent a chain of short edges welding all the way around a thin limb inside one cell. */
	private static byte normalSide(float[] v, int o) {
		int axis = Math.abs(v[o + 3]) >= Math.abs(v[o + 4]) ? 0 : 1;
		if (Math.abs(v[o + 5]) > Math.abs(v[o + 3 + axis])) {
			axis = 2;
		}
		return (byte) (2 * axis + (v[o + 3 + axis] > 0 ? 1 : 0));
	}

	private record Position(float x, float y, float z) {}

	/** Reconstruct shared positions from the unindexed quad stream, recording where their corner attributes split. */
	private static final class Topology {
		final int[] vertex, first, shape;
		final boolean[] uvSeam, crease;
		final Island[] islands;
		final int size;

		Topology(Part part) {
			float[] v = part.vertices();
			int count = part.vertexCount();
			this.vertex = new int[count];
			this.first = new int[count];
			this.uvSeam = new boolean[count];
			this.crease = new boolean[count];
			Object2IntOpenHashMap<Position> index = new Object2IntOpenHashMap<>();
			index.defaultReturnValue(-1);
			boolean textured = false;
			for (int i = 0; i < count; i++) {
				int o = i * 8;
				textured |= v[o + 6] != 0 || v[o + 7] != 0;
				// -0 and +0 denote the same position on a seam.
				int id = index.putIfAbsent(new Position(v[o] + 0.0F, v[o + 1] + 0.0F, v[o + 2] + 0.0F), index.size());
				if (id < 0) {
					id = index.size() - 1;
					this.first[id] = i;
				} else {
					int f = this.first[id];
					this.uvSeam[id] |= v[o + 6] != v[f * 8 + 6] || v[o + 7] != v[f * 8 + 7];
					this.crease[id] |= part.colors()[i] != part.colors()[f] || facing(v, i, f) < 0.75F;
				}
				this.vertex[i] = id;
			}
			this.size = index.size();
			this.shape = groups(this.size);
			for (int q = 0; q < count; q += 4) {
				for (int k = 1; k < 4; k++) {
					join(this.shape, this.vertex[q], this.vertex[q + k]);
				}
			}
			if (textured) {
				this.pinChartBorders(v);
			}
			this.islands = new Island[this.size];
			for (int i = 0; i < this.size; i++) {
				int id = root(this.shape, i);
				if (this.islands[id] == null) {
					this.islands[id] = new Island();
				}
				this.islands[id].include(v, this.first[i] * 8);
			}
		}

		/** Split UVs are pinned above. Also pin open borders (the other side may be another Part) and mirrored UV folds. */
		private void pinChartBorders(float[] v) {
			Long2IntOpenHashMap edges = new Long2IntOpenHashMap();
			byte[] winding = new byte[this.size];
			for (int q = 0; q < this.vertex.length; q += 4) {
				double area = 0;
				for (int k = 0; k < 4; k++) {
					int ca = q + k, cb = q + ((k + 1) & 3);
					int a = this.vertex[ca], b = this.vertex[cb];
					if (a != b) {
						edges.addTo((long) Math.min(a, b) << 32 | Math.max(a, b), 1);
					}
					area += (double) v[ca * 8 + 6] * v[cb * 8 + 7] - (double) v[ca * 8 + 7] * v[cb * 8 + 6];
				}
				int sign = area > 0 ? 1 : area < 0 ? 2 : 0;
				for (int k = 0; k < 4; k++) {
					int id = this.vertex[q + k];
					winding[id] |= sign;
					this.uvSeam[id] |= winding[id] == 3;
				}
			}
			for (var it = edges.long2IntEntrySet().fastIterator(); it.hasNext();) {
				var edge = it.next();
				if (edge.getIntValue() != 2) {
					long key = edge.getLongKey();
					this.uvSeam[(int) (key >>> 32)] = this.uvSeam[(int) key] = true;
				}
			}
		}

		Island island(int vertex) {
			return this.islands[this.shape[vertex]];
		}

		Part emit(Part part, int[] cluster) {
			for (int i = 0; i < this.size; i++) {
				root(cluster, i); // flatten once, for both passes over the faces
			}
			int count = part.vertexCount();
			int[] ring = new int[4];
			for (int q = 0; q < count; q += 4) {
				Island island = this.island(this.vertex[q]);
				island.faces++;
				if (this.ring(q, cluster, ring) >= 3) {
					island.kept++;
				}
			}
			int corners = 0;
			for (Island island : this.islands) {
				if (island != null) {
					// Don't erase a disconnected feature, or distort one for no savings.
					island.original = island.kept < 4 || island.kept == island.faces;
					corners += (island.original ? island.faces : island.kept) * 4;
				}
			}
			if (corners == count) {
				return part;
			}
			Samples samples = new Samples(part.vertices(), this.first, cluster);
			float[] out = new float[corners * 8];
			int[] colors = new int[corners];
			int dst = 0;
			for (int q = 0; q < count; q += 4) {
				boolean original = this.island(this.vertex[q]).original;
				int size = original ? 4 : this.ring(q, cluster, ring);
				if (size < 3) {
					continue;
				}
				for (int k = 0; k < 4; k++) {
					int src = original ? q + k : ring[Math.min(k, size - 1)];
					int id = this.vertex[src], c = cluster[id];
					boolean merged = !original && samples.members[c] > 1;
					// Two faces can meet at the same snapped position without sharing shading or paint.
					int surface = merged && !this.crease[id] ? samples.nearest[c] : src;
					System.arraycopy(part.vertices(), surface * 8, out, dst * 8, 8);
					if (merged) {
						for (int j = 0; j < 8; j++) {
							if (!this.crease[id] || j < 3 || j >= 6) {
								out[dst * 8 + j] = (float) samples.center[c * 8 + j];
							}
						}
					}
					colors[dst++] = part.colors()[surface];
				}
			}
			return new Part(out, colors, part.pivot(), part.hand());
		}

		/** Keep face order/winding. A triangle repeats its last corner, just like the OBJ loader. */
		private int ring(int q, int[] cluster, int[] ring) {
			int size = 0, prev = -1;
			for (int i = q; i < q + 4; i++) {
				int id = cluster[this.vertex[i]];
				if (id != prev) {
					ring[size++] = i;
					prev = id;
				}
			}
			if (size > 1 && prev == cluster[this.vertex[ring[0]]]) {
				size--;
			}
			if (size == 4 && (cluster[this.vertex[ring[0]]] == cluster[this.vertex[ring[2]]] || cluster[this.vertex[ring[1]]] == cluster[this.vertex[ring[3]]])) {
				return 0; // folded onto two edges
			}
			return size;
		}
	}

	/** Interpolate position and UV together inside one chart. Sample paint from a real vertex, not a new mixed material. */
	private static final class Samples {
		final int[] members, nearest;
		final double[] center;

		Samples(float[] v, int[] first, int[] cluster) {
			int n = cluster.length;
			this.members = new int[n];
			this.nearest = new int[n];
			this.center = new double[8 * n];
			for (int i = 0; i < n; i++) {
				int c = cluster[i];
				this.members[c]++;
				for (int j = 0; j < 8; j++) {
					this.center[c * 8 + j] += v[first[i] * 8 + j];
				}
			}
			for (int c = 0; c < n; c++) {
				if (this.members[c] > 1) {
					int o = c * 8;
					double nx = this.center[o + 3], ny = this.center[o + 4], nz = this.center[o + 5];
					double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
					for (int j = 0; j < 8; j++) {
						this.center[o + j] /= j < 3 || j >= 6 ? this.members[c] : length > 0 ? length : 1;
					}
				}
			}
			double[] error = new double[n];
			Arrays.fill(error, Double.POSITIVE_INFINITY);
			for (int i = 0; i < n; i++) {
				int c = cluster[i], o = first[i] * 8;
				double x = v[o] - this.center[c * 8], y = v[o + 1] - this.center[c * 8 + 1], z = v[o + 2] - this.center[c * 8 + 2];
				double d = x * x + y * y + z * z;
				if (d < error[c]) {
					error[c] = d;
					this.nearest[c] = first[i];
				}
			}
		}
	}

	private static final class Island {
		final float[] min = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE};
		final float[] max = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
		int faces, kept;
		boolean original;

		void include(float[] v, int o) {
			for (int axis = 0; axis < 3; axis++) {
				this.min[axis] = Math.min(this.min[axis], v[o + axis]);
				this.max[axis] = Math.max(this.max[axis], v[o + axis]);
			}
		}
	}

	private static float facing(float[] v, int a, int b) {
		a = a * 8 + 3;
		b = b * 8 + 3;
		return v[a] * v[b] + v[a + 1] * v[b + 1] + v[a + 2] * v[b + 2];
	}

	private static boolean similarColor(int a, int b) {
		return a >>> 24 == b >>> 24 && Math.abs((a >> 16 & 255) - (b >> 16 & 255)) <= 40
			&& Math.abs((a >> 8 & 255) - (b >> 8 & 255)) <= 40 && Math.abs((a & 255) - (b & 255)) <= 40;
	}

	private static int[] groups(int size) {
		int[] group = new int[size];
		Arrays.setAll(group, i -> i);
		return group;
	}

	private static int root(int[] group, int i) {
		int r = i;
		while (r != group[r]) {
			r = group[r];
		}
		while (i != r) {
			int next = group[i];
			group[i] = r;
			i = next;
		}
		return r;
	}

	private static void join(int[] group, int a, int b) {
		a = root(group, a);
		b = root(group, b);
		group[Math.max(a, b)] = Math.min(a, b);
	}
}
