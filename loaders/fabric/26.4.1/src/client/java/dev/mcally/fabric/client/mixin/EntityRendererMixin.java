package dev.mcally.fabric.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.mcally.fabric.client.McallyFabricClient;
import dev.mcally.fabric.client.RelationRenderState;
import dev.mcally.relation.Relation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
    @Inject(
            method = "extractNameTags(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;FDD)V",
            at = @At("TAIL")
    )
    private void mcally$resolveRelation(
            Entity entity, EntityRenderState state, float partialTicks, double nameTagDistance, double belowNameDistance, CallbackInfo ci
    ) {
        Relation relation = entity instanceof Player player
                ? McallyFabricClient.STORE.relationOf(player.getScoreboardName())
                : Relation.NEUTRAL;
        ((RelationRenderState) state).mcally$setRelation(relation);
    }

    @Inject(
            method = "submitNameDisplay(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;I)V",
            at = @At("TAIL")
    )
    private void mcally$submitRelationLine(
            EntityRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
            CameraRenderState camera, int offset, CallbackInfo ci
    ) {
        Relation relation = ((RelationRenderState) state).mcally$getRelation();
        if (relation == null || relation == Relation.NEUTRAL || state.nameTag == null
                || !McallyFabricClient.shows(relation)) {
            return;
        }
        Component line = Component.literal(McallyFabricClient.labelOf(relation))
                .withColor(McallyFabricClient.colorOf(relation));
        // Marker height gap above the vanilla nametag, doubled when a score line sits below it.
        float lift = (state.scoreText != null ? 2 : 1) * McallyFabricClient.labelHeightPx() * 0.025F;
        poseStack.pushPose();
        poseStack.translate(0.0F, lift, 0.0F);
        submitNodeCollector.submitNameTag(poseStack, state.nameTagAttachment, offset, line, !state.isDiscrete, state.lightCoords, camera);
        poseStack.popPose();
    }
}
