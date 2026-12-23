// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import dev.xmas.Xmas;
import dev.xmas.registry.ModItems;
import dev.xmas.wish.ChristmasList;
import dev.xmas.wish.WishText;
import dev.xmas.wish.Wishes;
import dev.xmas.wish.WriteListPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;

/**
 * Writing a Christmas list: ten ruled lines, one item each. A line turns black when it names an item and is red until
 * then (owner, 2026-12-23); orange for the few things Santa can't bring. Closing it saves it.
 */
final class ChristmasListScreen extends Screen {
	private static final Identifier PAPER = Xmas.id("textures/gui/christmas_list.png");
	private static final int WIDTH = 196, HEIGHT = 208, FIRST_LINE = 30, LINE_GAP = 15, MARGIN = 22;
	private static final int BLACK = 0xFF000000, RED = 0xFFD01818, ORANGE = 0xFFC06A00, FAINT = 0xFF8A7458, HEADING = 0xFF9A1420;

	private final InteractionHand hand;
	private final ChristmasList list;
	private final boolean editable;
	private final Map<String, List<Identifier>> names = Wishes.names();
	private final List<EditBox> boxes = new ArrayList<>();
	private final List<String> texts = new ArrayList<>();
	private boolean saved;

	private ChristmasListScreen(Player player, InteractionHand hand) {
		super(Component.translatable("item.xmas.christmas_list"));
		this.hand = hand;
		this.list = player.getItemInHand(hand).getOrDefault(ModItems.CHRISTMAS_LIST_DATA, ChristmasList.BLANK);
		this.editable = list.canEdit(player.getUUID());
		for (int i = 0; i < ChristmasList.MAX_LINES; i++) {
			texts.add(i < list.lines().size() ? list.lines().get(i).text() : "");
		}
	}

	static void open(Player player, InteractionHand hand) {
		net.minecraft.client.Minecraft.getInstance().gui.setScreen(new ChristmasListScreen(player, hand));
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return Math.max(2, (height - HEIGHT - 26) / 2);
	}

	@Override
	protected void init() {
		boxes.clear();
		for (int i = 0; i < ChristmasList.MAX_LINES; i++) {
			int line = i;
			EditBox box = new EditBox(font, left() + MARGIN + 12, top() + FIRST_LINE + i * LINE_GAP, WIDTH - 2 * MARGIN - 12, 12,
					Component.translatable("xmas.list.line", i + 1));
			box.setBordered(false);
			box.setTextShadow(false);
			box.setMaxLength(ChristmasList.MAX_LENGTH);
			box.setEditable(editable);
			box.setValue(texts.get(i));
			box.setResponder(text -> {
				texts.set(line, text);
				colour(box);
			});
			colour(box);
			boxes.add(addRenderableWidget(box));
		}
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
				.bounds(width / 2 - 50, top() + HEIGHT + 4, 100, 20).build());
	}

	@Override
	protected void setInitialFocus() {
		if (editable) {
			setInitialFocus(boxes.stream().filter(b -> b.getValue().isEmpty()).findFirst().orElse(boxes.getFirst()));
		}
	}

	private List<Identifier> items(String text) {
		String name = WishText.tidy(text);
		return name.isEmpty() ? List.of() : names.getOrDefault(name, List.of());
	}

	private int colourOf(String text) {
		List<Identifier> items = items(text);
		return items.isEmpty() ? RED : items.stream().anyMatch(Wishes::canBring) ? BLACK : ORANGE;
	}

	private void colour(EditBox box) {
		int c = colourOf(box.getValue());
		box.setTextColor(c);
		box.setTextColorUneditable(c);
	}

	/** Enter and the arrow keys move between lines. */
	@Override
	public boolean keyPressed(KeyEvent event) {
		int at = getFocused() instanceof EditBox b ? boxes.indexOf(b) : -1;
		if (at >= 0) {
			int step = event.isDown() || event.isConfirmation() ? 1 : event.isUp() ? -1 : 0;
			if (step != 0) {
				setFocused(boxes.get(Math.clamp(at + step, 0, boxes.size() - 1)));
				return true;
			}
		}
		return super.keyPressed(event);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		g.blit(RenderPipelines.GUI_TEXTURED, PAPER, left(), top(), 0, 0, WIDTH, HEIGHT, 256, 256);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		Component heading = list.authorName().isEmpty() ? Component.translatable("xmas.list.heading")
				: Component.translatable("xmas.list.heading_of", list.authorName());
		g.text(font, heading, (width - font.width(heading)) / 2, top() + 14, HEADING, false);
		for (int i = 0; i < boxes.size(); i++) {
			String number = Integer.toString(i + 1);
			g.text(font, number, left() + MARGIN + 7 - font.width(number), top() + FIRST_LINE + i * LINE_GAP, FAINT, false);
		}
		// What the colour of the line being written means.
		String text = getFocused() instanceof EditBox b ? b.getValue() : "";
		Component note = Component.translatable(WishText.tidy(text).isEmpty() ? "xmas.list.note.empty" : switch (colourOf(text)) {
			case BLACK -> "xmas.list.note.good";
			case ORANGE -> "xmas.list.note.cannot";
			default -> "xmas.list.note.unknown";
		});
		if (editable) {
			g.text(font, note, (width - font.width(note)) / 2, top() + HEIGHT - 24, FAINT, false);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void removed() {
		super.removed();
		if (saved || !editable) {
			return;
		}
		saved = true;
		List<ChristmasList.Line> lines = new ArrayList<>();
		for (String text : texts) {
			lines.add(new ChristmasList.Line(text, items(text)));
		}
		while (!lines.isEmpty() && lines.getLast().text().isBlank()) {
			lines.removeLast();
		}
		if (!lines.equals(list.lines()) && ClientPlayNetworking.canSend(WriteListPayload.TYPE)) {
			ClientPlayNetworking.send(new WriteListPayload(hand == InteractionHand.MAIN_HAND, lines));
		}
	}
}
