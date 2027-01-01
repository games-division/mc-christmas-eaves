// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import dev.xmas.gift.GiftRules;
import dev.xmas.village.ListsPayload;
import dev.xmas.village.WriteNamePayload;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Santa's Naughty and Nice Lists: write a name on either, or click one to cross it off. */
final class NaughtyNiceScreen extends Screen {
	private static final int WIDTH = 260, HEIGHT = 231, ROWS = 7, ROW = 17, DAY = 24_000;
	private static final int INK = 0xFF4A2F1B, RED = 0xFFB01820, GREEN = 0xFF1E7A34, FADED = 0xFF8A6E50;

	private ListsPayload state;
	private int page;
	private String typed = "";
	private EditBox box;
	private Button naughty, nice;

	private NaughtyNiceScreen(ListsPayload state) {
		super(Component.translatable("block.xmas.naughty_nice_list"));
		this.state = state;
	}

	static void register() {
		ClientPlayNetworking.registerGlobalReceiver(ListsPayload.TYPE, (payload, ctx) -> {
			Minecraft game = Minecraft.getInstance();
			NaughtyNiceScreen open = game.gui.screen() instanceof NaughtyNiceScreen s ? s : null;
			if (payload.caught()) {
				if (open != null) open.onClose();
			} else if (open != null) {
				open.state = payload;
				open.typed = "";
				open.rebuildWidgets();
			} else {
				game.gui.setScreen(new NaughtyNiceScreen(payload));
			}
		});
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return Math.max(2, (height - HEIGHT) / 2);
	}

	private List<ListsPayload.Row> rows(boolean nice) {
		return state.rows().stream().filter(r -> r.nice() == nice).toList();
	}

	private int pages() {
		return Math.max(1, (Math.max(rows(true).size(), rows(false).size()) + ROWS - 1) / ROWS);
	}

	@Override
	protected void init() {
		page = Math.min(page, pages() - 1);
		int half = (WIDTH - 30) / 2, foot = top() + 40 + ROWS * ROW + 4;
		for (int side = 0; side < 2; side++) {
			List<ListsPayload.Row> rows = rows(side == 1);
			for (int i = page * ROWS; i < Math.min(rows.size(), (page + 1) * ROWS); i++) {
				ListsPayload.Row row = rows.get(i);
				int days = Math.max(1, (row.left() + DAY - 1) / DAY);
				addRenderableWidget(Button.builder(Component.literal(row.name()), b -> send(row.name(), WriteNamePayload.OFF))
						.tooltip(Tooltip.create(Component.translatable(days == 1 ? "xmas.lists.left.one" : "xmas.lists.left", days)))
						.bounds(left() + 10 + side * (half + 10), top() + 40 + (i % ROWS) * ROW, half, ROW - 2).build());
			}
		}
		if (pages() > 1) {
			addRenderableWidget(Button.builder(Component.literal("<"), b -> turn(-1)).bounds(left() + WIDTH / 2 - 24, foot, 20, 14).build());
			addRenderableWidget(Button.builder(Component.literal(">"), b -> turn(1)).bounds(left() + WIDTH / 2 + 4, foot, 20, 14).build());
		}
		box = new EditBox(font, left() + 10, foot + 18, WIDTH - 20, 18, Component.translatable("xmas.lists.name"));
		box.setMaxLength(16);
		box.setHint(Component.translatable("xmas.lists.name"));
		box.setValue(typed);
		box.setResponder(this::typed);
		addRenderableWidget(box);
		naughty = addRenderableWidget(Button.builder(Component.translatable("xmas.lists.add_naughty"), b -> send(name(), WriteNamePayload.NAUGHTY)).bounds(left() + 10, foot + 40, half, 20).build());
		nice = addRenderableWidget(Button.builder(Component.translatable("xmas.lists.add_nice"), b -> send(name(), WriteNamePayload.NICE)).bounds(left() + 20 + half, foot + 40, half, 20).build());
		typed(typed);
		setInitialFocus(box);
	}

	private void turn(int by) {
		page = Math.floorMod(page + by, pages());
		rebuildWidgets();
	}

	private void typed(String now) {
		typed = now;
		String rest = rest();
		box.setSuggestion(rest.isEmpty() ? null : rest);
		naughty.active = nice.active = GiftRules.isPlayerName(name());
	}

	/** Whatever's typed, finished off as the name of someone who's playing if it could be one. */
	private String name() {
		return typed.trim() + rest();
	}

	private String rest() {
		String start = typed.trim().toLowerCase(Locale.ROOT);
		if (start.isEmpty() || minecraft.getConnection() == null) return "";
		return minecraft.getConnection().getOnlinePlayers().stream().map(p -> p.getProfile().name()).filter(n -> n.toLowerCase(Locale.ROOT).startsWith(start)).sorted().findFirst().map(n -> n.substring(start.length())).orElse("");
	}

	private void send(String name, int action) {
		ClientPlayNetworking.send(new WriteNamePayload(state.pos(), name, action));
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		int x = left(), y = top();
		g.fill(x - 3, y - 3, x + WIDTH + 3, y + HEIGHT + 3, 0xFF5A3418);
		g.fill(x - 1, y - 1, x + WIDTH + 1, y + HEIGHT + 1, 0xFFD9A52E);
		g.fill(x, y, x + WIDTH, y + HEIGHT, 0xFFF6E7C4);
		g.fill(x + WIDTH / 2, y + 24, x + WIDTH / 2 + 1, y + 40 + ROWS * ROW, 0xFFD8BE8C);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		centred(g, title, width / 2, top() + 8, INK);
		for (int side = 0; side < 2; side++) {
			int middle = left() + WIDTH / 4 + side * WIDTH / 2;
			centred(g, Component.translatable(side == 1 ? "xmas.lists.nice" : "xmas.lists.naughty"), middle, top() + 26, side == 1 ? GREEN : RED);
			if (rows(side == 1).isEmpty()) centred(g, Component.translatable("xmas.lists.nobody"), middle, top() + 46, FADED);
		}
	}

	private void centred(GuiGraphicsExtractor g, Component text, int x, int y, int colour) {
		g.text(font, text, x - font.width(text) / 2, y, colour, false);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
