package dev.xmas.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.xmas.Xmas;
import dev.xmas.frostheim.CandyNights;
import dev.xmas.frostheim.Frostheim;
import dev.xmas.frostheim.VillageWay;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.util.Mth;
import org.joml.Vector4f;

/**
 * Northern lights over Frostheim, every night (owner, 2026-12-30). It nearly always snows there, so unlike the stars they show
 * through it. Some nights over Christmas they're candy cane striped ({@link CandyNights}). They stream towards Santa's village ({@link VillageWay}). The ribbons are one still mesh; the shader makes them wave.
 */
public final class Aurora {
	private static final int RIBBONS = 4;
	private static final int PIECES = 96;
	private static final float THROUGH_SNOW = 0.7f;

	/** Optional: where it can't be made there's just no aurora. */
	private static final RenderPipeline PIPELINE = RenderPipelines.registerOptional(RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
			.withBindGroupLayout(BindGroupLayouts.PROJECTION)
			.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
			.withLocation(Xmas.id("pipeline/aurora"))
			.withVertexShader(Xmas.id("core/aurora"))
			.withFragmentShader(Xmas.id("core/aurora"))
			.withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
			.withVertexBinding(0, DefaultVertexFormat.POSITION)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withCull(false)
			.build());

	private static GpuBuffer ribbons;

	/** Ticks to turn into candy canes, or back. */
	private static final float FADE = 100;
	private static boolean candy;
	private static float stripes;
	/** Which way they stream, in radians round from east towards south, and which way they should: to Santa's village. */
	private static float way, toWay;
	private static boolean known;

	private Aurora() {}

	/** Before the game makes its pipelines. */
	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(CandyNights.Payload.TYPE, (payload, ctx) -> candy = payload.candy());
		ClientPlayNetworking.registerGlobalReceiver(VillageWay.Payload.TYPE, (payload, ctx) -> {
			toWay = payload.bearing();
			if (!known) way = toWay;
			known = true;
		});
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			stripes = Mth.approach(stripes, candy ? 1 : 0, 1f / FADE);
			way += (float) Math.IEEEremainder(toWay - way, Math.PI * 2) * 0.02f;
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			candy = false;
			stripes = 0;
			known = false;
		});
	}

	/** How bright, with the sun at this angle (0 at noon, in radians) and this much snow falling. */
	static float strength(float sunAngle, float snow) {
		return Mth.smoothstep(Mth.clamp((-Mth.cos(sunAngle) - 0.1f) / 0.4f, 0, 1)) * Mth.lerp(snow, 1, THROUGH_SNOW);
	}

	/** Right after the stars. */
	public static void render(RenderPass pass, float sunAngle, float clear) {
		var level = Minecraft.getInstance().level;
		if (level == null || level.dimension() != Frostheim.LEVEL) return;
		float strength = strength(sunAngle, 1 - clear);
		CompiledRenderPipeline pipeline = strength > 0 ? RenderSystem.getCompiledPipelineNullable(PIPELINE) : null;
		if (pipeline == null) return;
		if (ribbons == null) ribbons = mesh();
		int indices = RIBBONS * PIECES * 6;
		var quads = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
		var indexBuffer = quads.getBuffer(indices);
		var transforms = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy().rotateY(-way), new Vector4f(stripes, 0, 0, strength));
		pass.pushDebugGroup(() -> "Aurora");
		pass.setPipeline(pipeline);
		RenderSystem.bindDefaultUniforms(pass);
		pass.setUniform("DynamicTransforms", transforms);
		pass.setVertexBuffer(0, ribbons.slice());
		pass.setIndexBuffer(indexBuffer, quads.type());
		pass.drawIndexed(indices, 1, 0, 0, 0);
		pass.popDebugGroup();
	}

	private static GpuBuffer mesh() {
		try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(DefaultVertexFormat.POSITION.getVertexSize() * RIBBONS * PIECES * 4)) {
			BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION);
			for (int r = 0; r < RIBBONS; r++) {
				for (int i = 0; i < PIECES; i++) {
					float from = 2f * i / PIECES - 1;
					float to = 2f * (i + 1) / PIECES - 1;
					builder.addVertex(from, 0, r);
					builder.addVertex(to, 0, r);
					builder.addVertex(to, 1, r);
					builder.addVertex(from, 1, r);
				}
			}
			try (MeshData mesh = builder.buildOrThrow()) {
				return RenderSystem.getDevice().createBuffer(() -> "Aurora", GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
			}
		}
	}
}
