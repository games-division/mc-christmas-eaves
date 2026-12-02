// This Source Code Form is subject to the terms of the Mozilla Public
// License, v. 2.0. If a copy of the MPL was not distributed with this
// file, You can obtain one at https://mozilla.org/MPL/2.0/.
package dev.xmas;

import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** XMAS: Christmas lights, radiata pines, decorations, presents and a visit from Santa. Design: DESIGN.md. */
public class Xmas implements ModInitializer {
	public static final String MOD_ID = "xmas";
	public static final Logger LOG = LoggerFactory.getLogger("XMAS");

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		LOG.info("XMAS loaded");
	}
}
