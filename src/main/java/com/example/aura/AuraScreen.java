package com.example.aura;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Starry-sky menu in the style of Pulse Visual: dark panel, category tabs, module rows with switches. */
public class AuraScreen extends Screen {

	private static final int PW = 460;
	private static final int PH = 300;
	private static final int SIDE = 120;
	private static final int ROW = 28;
	private static final int GAP = 4;
	private static final int ACCENT = 0xFF8B5CF6;
	private static final String[] TABS = {"Бой", "Визуал"};

	private interface BoolGet { boolean get(); }
	private interface Act { void run(); }
	private interface StrGet { String get(); }

	private static final class Row {
		final String name;
		final String desc;
		final BoolGet state; // null for value rows
		final StrGet value;
		final Act click;

		Row(String name, String desc, BoolGet state, StrGet value, Act click) {
			this.name = name;
			this.desc = desc;
			this.state = state;
			this.value = value;
			this.click = click;
		}
	}

	private static int tab = 0;
	private int px, py;
	private final float[] starX = new float[150];
	private final float[] starY = new float[150];
	private final float[] starPhase = new float[150];
	private final int[] starSize = new int[150];

	public AuraScreen() {
		super(Component.literal("Aura Mod 3"));
		Random rnd = new Random(7);
		for (int i = 0; i < starX.length; i++) {
			starX[i] = rnd.nextFloat();
			starY[i] = rnd.nextFloat();
			starPhase[i] = rnd.nextFloat() * 6.28f;
			starSize[i] = rnd.nextInt(5) == 0 ? 2 : 1;
		}
	}

	private List<Row> rows() {
		List<Row> l = new ArrayList<>();
		if (tab == 0) {
			l.add(new Row("Килаура + автонаводка", "Бьёт и наводится сам (R)",
					() -> AuraClient.killAura, null, () -> AuraClient.killAura = !AuraClient.killAura));
			l.add(new Row("Погоня", "Зажми W — бежит за целью",
					() -> AuraClient.chase, null, () -> AuraClient.chase = !AuraClient.chase));
			l.add(new Row("Авто-щит", "Щит в левой руке перед ударом",
					() -> AuraClient.autoShield, null, () -> AuraClient.autoShield = !AuraClient.autoShield));
			l.add(new Row("Авто-топор", "Сбивает щит противника",
					() -> AuraClient.autoAxe, null, () -> AuraClient.autoAxe = !AuraClient.autoAxe));
			l.add(new Row("Дистанция", "Нажми, чтобы менять",
					null, () -> String.valueOf(AuraClient.range), () -> {
						AuraClient.range += 0.5;
						if (AuraClient.range > 6.0) AuraClient.range = 3.0;
					}));
		} else {
			l.add(new Row("Подсветка игроков", "Свечение сквозь стены",
					() -> AuraClient.highlight, null, () -> AuraClient.highlight = !AuraClient.highlight));
			l.add(new Row("Меч", "Меньше, ниже, горизонтальный взмах",
					() -> AuraClient.swordTweak, null, () -> AuraClient.swordTweak = !AuraClient.swordTweak));
			l.add(new Row("Щит и огонь ниже", "Не закрывают экран",
					() -> AuraClient.handsTweak, null, () -> AuraClient.handsTweak = !AuraClient.handsTweak));
			l.add(new Row("Крылья", "Чёрно-фиолетовые крылья",
					() -> AuraClient.wings, null, () -> AuraClient.wings = !AuraClient.wings));
			l.add(new Row("Фиолетовое небо", "Луна, звёзды, без облаков",
					() -> AuraClient.nightSky, null, () -> AuraClient.nightSky = !AuraClient.nightSky));
			l.add(new Row("Туман", "Настоящий туман вдали",
					() -> AuraClient.fog, null, () -> AuraClient.fog = !AuraClient.fog));
			l.add(new Row("Звездопад", "Падающие звёзды",
					() -> AuraClient.stars, null, () -> AuraClient.stars = !AuraClient.stars));
		}
		return l;
	}

	@Override
	protected void init() {
		px = (this.width - PW) / 2;
		py = (this.height - PH) / 2;

		// invisible buttons: they only catch clicks, everything is drawn in render()
		for (int i = 0; i < TABS.length; i++) {
			final int idx = i;
			Button b = Button.builder(Component.empty(), x -> {
				tab = idx;
				this.rebuildWidgets();
			}).bounds(px + 8, py + 60 + i * 28, SIDE - 16, 24).build();
			b.setAlpha(0.0f);
			this.addRenderableWidget(b);
		}

		int rx = px + SIDE + 14;
		int rw = PW - SIDE - 28;
		int y = py + 44;
		for (Row row : rows()) {
			Button b = Button.builder(Component.empty(), x -> row.click.run())
					.bounds(rx, y, rw, ROW).build();
			b.setAlpha(0.0f);
			this.addRenderableWidget(b);
			y += ROW + GAP;
		}
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float partial) {
		super.render(g, mx, my, partial);
		long t = System.currentTimeMillis();

		// ---- starry sky ----
		g.fillGradient(0, 0, this.width, this.height, 0xEE04061A, 0xEE1C0B3E);
		for (int i = 0; i < starX.length; i++) {
			double tw = 0.5 + 0.5 * Math.sin(t / 600.0 + starPhase[i]);
			int a = (int) (70 + 185 * tw);
			int sx = (int) (starX[i] * this.width);
			int sy = (int) (starY[i] * this.height);
			g.fill(sx, sy, sx + starSize[i], sy + starSize[i], (a << 24) | 0xFFFFFF);
		}
		// shooting star
		float q = (t % 6000L) / 6000.0f / 0.2f;
		if (q < 1.0f) {
			float hx = this.width * (0.1f + 0.7f * q);
			float hy = this.height * (0.05f + 0.35f * q);
			for (int i = 0; i < 12; i++) {
				int a = 230 - i * 19;
				int xx = (int) (hx - i * 4);
				int yy = (int) (hy - i * 2);
				g.fill(xx, yy, xx + 2, yy + 2, (Math.max(a, 0) << 24) | 0xCFC4FF);
			}
		}

		// ---- panel ----
		g.fill(px - 1, py - 1, px + PW + 1, py + PH + 1, 0xFF3B2A7A);
		g.fill(px, py, px + PW, py + PH, 0xF20B0B1E);
		g.fill(px, py, px + SIDE, py + PH, 0xF2100F28);
		g.fill(px + SIDE, py, px + SIDE + 1, py + PH, 0xFF241F4D);

		g.drawString(this.font, "AURA", px + 16, py + 16, ACCENT);
		g.drawString(this.font, "Mod 3", px + 16, py + 28, 0xFF8A88B0);

		for (int i = 0; i < TABS.length; i++) {
			int ty = py + 60 + i * 28;
			boolean sel = i == tab;
			boolean hov = mx >= px + 8 && mx < px + SIDE - 8 && my >= ty && my < ty + 24;
			if (sel || hov) {
				g.fill(px + 8, ty, px + SIDE - 8, ty + 24, sel ? 0xFF241F4D : 0xFF1A1838);
			}
			if (sel) g.fill(px + 8, ty, px + 10, ty + 24, ACCENT);
			g.drawString(this.font, TABS[i], px + 20, ty + 8, sel ? 0xFFFFFFFF : 0xFFA9A7CC);
		}

		// ---- module rows ----
		int rx = px + SIDE + 14;
		int rw = PW - SIDE - 28;
		g.drawString(this.font, TABS[tab], rx, py + 20, 0xFFFFFFFF);
		int y = py + 44;
		for (Row row : rows()) {
			boolean hov = mx >= rx && mx < rx + rw && my >= y && my < y + ROW;
			boolean on = row.state != null && row.state.get();
			g.fill(rx, y, rx + rw, y + ROW, hov ? 0xFF1D1B40 : 0xFF141330);
			if (on) g.fill(rx, y, rx + 2, y + ROW, ACCENT);
			g.drawString(this.font, row.name, rx + 10, y + 5, 0xFFFFFFFF);
			g.drawString(this.font, row.desc, rx + 10, y + 16, 0xFF8A88B0);

			if (row.state != null) {
				int sx = rx + rw - 38;
				int sy = y + 8;
				g.fill(sx, sy, sx + 28, sy + 12, on ? ACCENT : 0xFF3A3956);
				int kx = on ? sx + 17 : sx + 1;
				g.fill(kx, sy + 1, kx + 10, sy + 11, 0xFFFFFFFF);
			} else if (row.value != null) {
				String v = row.value.get();
				g.drawString(this.font, v, rx + rw - 12 - this.font.width(v), y + 10, 0xFFC4B5FD);
			}
			y += ROW + GAP;
		}

		g.drawString(this.font, "Right Shift — меню   |   R — килаура", rx, py + PH - 16, 0xFF6C6A94);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
