package com.customitems.client.gui;

import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** 8x4 grid of ready-made colours. */
public class PaletteWidget extends AbstractWidget {
	private static final int COLS = 8;
	private static final int ROWS = 4;
	private static final int[] COLORS = build();

	public int selected = 0xFFFFFFFF;

	private final int cell;
	private final IntConsumer onSelect;

	public PaletteWidget(int x, int y, int cell, IntConsumer onSelect) {
		super(x, y, COLS * cell, ROWS * cell, Component.empty());
		this.cell = cell;
		this.onSelect = onSelect;
	}

	private static int[] build() {
		int[] out = new int[COLS * ROWS];
		for (int i = 0; i < COLS; i++) {
			int v = Math.round(i * 255f / (COLS - 1));
			out[i] = 0xFF000000 | (v << 16) | (v << 8) | v;
		}
		float[] hues = {0, 30, 55, 120, 175, 215, 270, 320};
		for (int i = 0; i < COLS; i++) {
			out[COLS + i] = hsv(hues[i], 1.0f, 1.0f);
			out[2 * COLS + i] = hsv(hues[i], 0.55f, 1.0f);
			out[3 * COLS + i] = hsv(hues[i], 1.0f, 0.55f);
		}
		return out;
	}

	private static int hsv(float h, float s, float v) {
		float c = v * s;
		float hp = (h % 360f) / 60f;
		float x = c * (1 - Math.abs(hp % 2 - 1));
		float r = 0, g = 0, b = 0;
		if (hp < 1) { r = c; g = x; }
		else if (hp < 2) { r = x; g = c; }
		else if (hp < 3) { g = c; b = x; }
		else if (hp < 4) { g = x; b = c; }
		else if (hp < 5) { r = x; b = c; }
		else { r = c; b = x; }
		float m = v - c;
		int ri = Math.round((r + m) * 255);
		int gi = Math.round((g + m) * 255);
		int bi = Math.round((b + m) * 255);
		return 0xFF000000 | (ri << 16) | (gi << 8) | bi;
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		for (int i = 0; i < COLORS.length; i++) {
			int x = getX() + (i % COLS) * cell;
			int y = getY() + (i / COLS) * cell;
			graphics.fill(x, y, x + cell, y + cell, COLORS[i]);
			if (COLORS[i] == selected) {
				graphics.outline(x, y, cell, cell, 0xFFFFFFFF);
			}
		}
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		int cx = (int) Math.floor((event.x() - getX()) / cell);
		int cy = (int) Math.floor((event.y() - getY()) / cell);
		if (cx < 0 || cy < 0 || cx >= COLS || cy >= ROWS) {
			return;
		}
		int c = COLORS[cy * COLS + cx];
		selected = c;
		onSelect.accept(c);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
	}
}
