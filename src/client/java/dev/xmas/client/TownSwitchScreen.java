// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import dev.xmas.town.SwitchOnTimes;
import dev.xmas.town.TownLights;
import dev.xmas.town.TownLightsData;
import dev.xmas.town.TownSwitchPayload;
import dev.xmas.town.UseTownSwitchPayload;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.IntFunction;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** The town light switch: pick the day and time with - and +, or switch the lights on or off now. */
final class TownSwitchScreen extends Screen {
	private static final int WIDTH = 220, HEIGHT = 190, ROW = 22;
	private static final int WHITE = 0xFFFFFFFF, GREY = 0xFFB8BCC4, GOLD = 0xFFF8C82E;
	private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

	private final TownSwitchPayload state;
	/** How far the server's clock is ahead of this computer's, in seconds, so the screen can keep showing it. */
	private final long ahead;
	private LocalDateTime pick;

	private TownSwitchScreen(TownSwitchPayload state) {
		super(Component.translatable("block.xmas.town_light_switch"));
		this.state = state;
		this.ahead = state.now() - TownLightsData.seconds(LocalDateTime.now());
		this.pick = state.at() >= 0 ? TownLightsData.time(state.at()).withSecond(0) : SwitchOnTimes.suggest(serverNow());
	}

	static void register() {
		ClientPlayNetworking.registerGlobalReceiver(TownSwitchPayload.TYPE,
				(payload, ctx) -> Minecraft.getInstance().gui.setScreen(new TownSwitchScreen(payload)));
	}

	private LocalDateTime serverNow() {
		return LocalDateTime.now().plusSeconds(ahead);
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return Math.max(2, (height - HEIGHT) / 2);
	}

	private int row(int i) {
		return top() + 50 + i * ROW;
	}

	@Override
	protected void init() {
		stepper(0, n -> pick.plusDays(n));
		stepper(1, n -> pick.plusMonths(n));
		stepper(2, n -> pick.plusHours(n));
		stepper(3, n -> pick.plusMinutes(n * 5L - Math.floorMod(pick.getMinute(), 5) * (n > 0 ? 1 : 0)));
		int half = (WIDTH - 24) / 2;
		boolean set = state.at() >= 0;
		send(set ? "xmas.town.change" : "xmas.town.set", left() + 10, row(4) + 2, half, UseTownSwitchPayload.SET);
		if (set) {
			send("xmas.town.cancel", left() + 14 + half, row(4) + 2, half, UseTownSwitchPayload.CANCEL);
		} else {
			addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose()).bounds(left() + 14 + half, row(4) + 2, half, 20).build());
		}
		send(state.on() ? "xmas.town.off" : "xmas.town.now", left() + 10, row(5) + 4, WIDTH - 20,
				state.on() ? UseTownSwitchPayload.OFF : UseTownSwitchPayload.NOW);
	}

	private void stepper(int i, IntFunction<LocalDateTime> step) {
		addRenderableWidget(Button.builder(Component.literal("-"), b -> pick = step.apply(-1)).bounds(left() + 10, row(i), 20, 20).build());
		addRenderableWidget(Button.builder(Component.literal("+"), b -> pick = step.apply(1)).bounds(left() + WIDTH - 30, row(i), 20, 20).build());
	}

	private void send(String key, int x, int y, int w, int action) {
		addRenderableWidget(Button.builder(Component.translatable(key), b -> {
			ClientPlayNetworking.send(new UseTownSwitchPayload(state.pos(), action, TownLightsData.seconds(pick)));
			onClose();
		}).bounds(x, y, w, 20).build());
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		g.fill(left() - 1, top() - 1, left() + WIDTH + 1, top() + HEIGHT + 1, 0xFFB01820);
		g.fill(left(), top(), left() + WIDTH, top() + HEIGHT, 0xF0182018);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		centred(g, title, top() + 7, GOLD);
		centred(g, state.controllers() == 0 ? Component.translatable("xmas.town.none")
				: Component.translatable("xmas.town.joined", state.controllers()), top() + 20, state.controllers() == 0 ? GOLD : GREY);
		centred(g, Component.translatable("xmas.town.clock", TownLights.format(serverNow())), top() + 33, GREY);
		centred(g, Component.translatable("xmas.town.day", pick.getDayOfMonth()), row(0) + 6, WHITE);
		centred(g, Component.literal(MONTH.format(pick)), row(1) + 6, WHITE);
		centred(g, Component.translatable("xmas.town.hour", String.format(Locale.ROOT, "%02d", pick.getHour())), row(2) + 6, WHITE);
		centred(g, Component.translatable("xmas.town.minute", String.format(Locale.ROOT, "%02d", pick.getMinute())), row(3) + 6, WHITE);
	}

	private void centred(GuiGraphicsExtractor g, Component text, int y, int colour) {
		g.text(font, text, (width - font.width(text)) / 2, y, colour, false);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
