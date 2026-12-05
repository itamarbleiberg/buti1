import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import javax.imageio.ImageIO;

/**
 * Bakes the wheel surfaces. Normal and selected wedges share geometry, so switching between them takes one blit
 * and never moves the picture or its hit target. The selected surface has a bright inward-pointing index mark.
 * The up-facing slice's bounds (in wheel radii) are also used in EmoteWheelScreen.
 * Run: {@code java tools/EmoteWheelTextures.java src/main/resources/assets/playercharacters/textures/gui}
 */
public class EmoteWheelTextures {
	static final double INNER = 0.44;
	static final double HALF_ANGLE = Math.toRadians(22.5 - 1.1);
	static final double PAD = 0.09;
	static final double CORNER = 0.05;
	static final double SLICE_HALF_WIDTH = Math.sin(Math.toRadians(22.5)) + PAD;
	static final double SLICE_TOP = -1 - PAD;
	static final double SLICE_BOTTOM = -INNER * Math.cos(Math.toRadians(22.5)) + PAD;
	static final int PIXELS_PER_UNIT = 300;

	public static void main(String[] args) throws IOException {
		File out = new File(args[0]);
		Files.createDirectories(out.toPath());
		write(out, "wheel_slice", slice(false));
		write(out, "wheel_slice_hover", slice(true));
		write(out, "wheel_hub", hub());
		write(out, "wheel_vignette", vignette());
		write(out, "wheel_arrow", arrow());
	}

	static void write(File folder, String name, BufferedImage image) throws IOException {
		ImageIO.write(image, "png", new File(folder, name + ".png"));
		Files.writeString(new File(folder, name + ".png.mcmeta").toPath(), "{\n  \"texture\": {\n    \"blur\": true,\n    \"clamp\": true\n  }\n}\n",
			StandardCharsets.UTF_8);
	}

	static BufferedImage slice(boolean selected) {
		int w = (int) Math.round(2 * SLICE_HALF_WIDTH * PIXELS_PER_UNIT);
		int h = (int) Math.round((SLICE_BOTTOM - SLICE_TOP) * PIXELS_PER_UNIT);
		int inner = selected ? 0x1D4247 : 0x19242F;
		int outer = selected ? 0x356863 : 0x2A3B4B;
		return draw(w, h, (u, v) -> {
			double x = -SLICE_HALF_WIDTH + u * w / PIXELS_PER_UNIT, y = SLICE_TOP + v * h / PIXELS_PER_UNIT;
			double r = Math.hypot(x, y), d = sliceDistance(r, Math.atan2(x, -y));
			double inside = coverage(d, 0.004);
			if (inside == 0) {
				return 0;
			}
			int color = mix(inner, outer, (r - INNER) / (1 - INNER));
			double rim = coverage(-d - (selected ? 0.018 : 0.009), 0.004);
			color = mix(color, selected ? 0xADEDE3 : 0x607381, rim);
			if (selected) {
				double mark = Math.max(Math.abs(x) - 0.085, 0.926 + Math.abs(x) * 0.62 - r);
				color = mix(color, 0xE4FFF8, coverage(mark, 0.004));
			}
			return argb(color, inside * (selected ? 0.99 : 0.94));
		});
	}

	/** Signed distance to a wedge with rounded corners; negative inside. */
	static double sliceDistance(double r, double angle) {
		double radial = Math.max(INNER - r, r - 1) + CORNER;
		double around = (Math.abs(angle) - HALF_ANGLE) * r + CORNER;
		return Math.hypot(Math.max(radial, 0), Math.max(around, 0)) + Math.min(Math.max(radial, around), 0) - CORNER;
	}

	static BufferedImage hub() {
		return draw(256, 256, (u, v) -> {
			double r = Math.hypot(u * 2 - 1, v * 2 - 1) / 0.86;
			int color = mix(0x273B47, 0x14212B, r);
			return argb(mix(color, 0x647985, coverage(0.979 - r, 0.006)), 0.97 * coverage(r - 1, 0.006));
		});
	}

	static BufferedImage vignette() {
		return draw(256, 256, (u, v) -> {
			double r = Math.hypot(u * 2 - 1, v * 2 - 1) / Math.sqrt(2);
			return argb(0x081019, 0.44 + 0.30 * r * r);
		});
	}

	/** A solid, tintable right chevron; the screen draws the hit target behind it. */
	static BufferedImage arrow() {
		return draw(64, 64, (u, v) -> {
			double x = u * 2 - 1, y = Math.abs(v * 2 - 1);
			double t = clamp(((x - 0.30) * -0.57 + y * 0.56) / (0.57 * 0.57 + 0.56 * 0.56));
			double d = Math.hypot(x - (0.30 - 0.57 * t), y - 0.56 * t) - 0.13;
			return argb(0xFFFFFF, coverage(d, 0.025));
		});
	}

	interface Pixel {
		int at(double u, double v);
	}

	/** Average four premultiplied samples, then store a straight-alpha pixel. */
	static BufferedImage draw(int w, int h, Pixel pixel) {
		BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int a = 0, r = 0, g = 0, b = 0;
				for (int s = 0; s < 4; s++) {
					int c = pixel.at((x + 0.25 + 0.5 * (s & 1)) / w, (y + 0.25 + 0.5 * (s >> 1)) / h);
					int alpha = c >>> 24;
					a += alpha;
					r += (c >> 16 & 255) * alpha;
					g += (c >> 8 & 255) * alpha;
					b += (c & 255) * alpha;
				}
				if (a > 0) {
					image.setRGB(x, y, (a + 2) / 4 << 24 | (r + a / 2) / a << 16 | (g + a / 2) / a << 8 | (b + a / 2) / a);
				}
			}
		}
		return image;
	}

	static double clamp(double value) {
		return Math.max(0, Math.min(1, value));
	}

	static double coverage(double distance, double width) {
		double t = clamp(0.5 - distance / width);
		return t * t * (3 - 2 * t);
	}

	static int argb(int color, double alpha) {
		return (int) Math.round(255 * alpha) << 24 | color;
	}

	static int mix(int a, int b, double t) {
		t = clamp(t);
		int r = (int) Math.round((a >> 16) * (1 - t) + (b >> 16) * t);
		int g = (int) Math.round((a >> 8 & 255) * (1 - t) + (b >> 8 & 255) * t);
		int blue = (int) Math.round((a & 255) * (1 - t) + (b & 255) * t);
		return r << 16 | g << 8 | blue;
	}
}
