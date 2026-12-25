// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas.client;

import dev.xmas.Xmas;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.WitchRenderer;
import net.minecraft.client.renderer.entity.state.WitchRenderState;
import net.minecraft.resources.Identifier;

/** The Gingerbread Witch: vanilla's witch model in clothes of her own. */
final class GingerbreadWitchRenderer extends WitchRenderer {
	private static final Identifier TEXTURE = Xmas.id("textures/entity/gingerbread_witch.png");

	GingerbreadWitchRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
	}

	@Override
	public Identifier getTextureLocation(WitchRenderState state) {
		return TEXTURE;
	}
}
