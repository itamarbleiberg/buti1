package com.playercharacters.config;

import org.jspecify.annotations.Nullable;

/** Local geometry quality for 3D characters, independent of character choice and Minecraft's video settings. */
public enum ModelGraphics {
	LOW("low"),
	MEDIUM("medium"),
	HIGH("high"),
	ULTRA("ultra");

	private final String id;

	ModelGraphics(String id) {
		this.id = id;
	}

	public String id() {
		return this.id;
	}

	/** Missing (older configs) and unrecognized values use the balanced setting. */
	public static ModelGraphics decode(@Nullable String id) {
		for (ModelGraphics graphics : values()) {
			if (graphics.id.equalsIgnoreCase(id)) {
				return graphics;
			}
		}
		return MEDIUM;
	}
}
