package com.customitems.client.gui;

import java.util.ArrayDeque;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** A small pixel-art editor. Edits the int[] (ARGB) it is given, in place. */
public class PixelCanvas extends AbstractWidget {
	public enum Tool {
		PEN, ERASER, FILL, PICK
	}

	public Tool tool = Tool.PEN;
	public int color = 0xFFFFFFFF;
	public boolean mirror = false;
	public IntConsumer onPick = c -> {
	};

	private final int size;
	private final int cell;
	private final int[] pixels;

	public PixelCanvas(int x, int y, int size, int cell, int[] pixels) {
		super(x, y, size * cell, size * cell, Component.empty());
		this.size = size;
		this.cell = cell;
		this.pixels = pixels;
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		int x0 = getX();
		int y0 = getY();
		graphics.outline(x0 - 1, y0 - 1, this.width + 2, this.height + 2, 0xFFFFFFFF);
		for (int py = 0; py < size; py++) {
			for (int px = 0; px < size; px++) {
				int x = x0 + px * cell;
				int y = y0 + py * cell;
				graphics.fill(x, y, x + cell, y + cell, ((px + py) & 1) == 0 ? 0xFF8C8C8C : 0xFF6F6F6F);
				int c = pixels[py * size + px];
				if ((c >>> 24) != 0) {
					graphics.fill(x, y, x + cell, y + cell, c);
				}
			}
		}
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		paint(event.x(), event.y(), false);
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double dragX, double dragY) {
		paint(event.x(), event.y(), true);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
	}

	private void paint(double mouseX, double mouseY, boolean dragging) {
		int px = (int) Math.floor((mouseX - getX()) / cell);
		int py = (int) Math.floor((mouseY - getY()) / cell);
		if (px < 0 || py < 0 || px >= size || py >= size) {
			return;
		}
		switch (tool) {
			case PEN -> set(px, py, color);
			case ERASER -> set(px, py, 0);
			case FILL -> {
				if (!dragging) {
					fill(px, py, color);
				}
			}
			case PICK -> {
				if (!dragging) {
					int c = pixels[py * size + px];
					if ((c >>> 24) != 0) {
						onPick.accept(c | 0xFF000000);
					}
				}
			}
		}
	}

	private void set(int px, int py, int argb) {
		pixels[py * size + px] = argb;
		if (mirror) {
			pixels[py * size + (size - 1 - px)] = argb;
		}
	}

	private void fill(int sx, int sy, int argb) {
		int target = pixels[sy * size + sx];
		if (target == argb) {
			return;
		}
		ArrayDeque<int[]> queue = new ArrayDeque<>();
		queue.add(new int[]{sx, sy});
		while (!queue.isEmpty()) {
			int[] p = queue.poll();
			int x = p[0];
			int y = p[1];
			if (x < 0 || y < 0 || x >= size || y >= size || pixels[y * size + x] != target) {
				continue;
			}
			pixels[y * size + x] = argb;
			queue.add(new int[]{x + 1, y});
			queue.add(new int[]{x - 1, y});
			queue.add(new int[]{x, y + 1});
			queue.add(new int[]{x, y - 1});
		}
	}
}
