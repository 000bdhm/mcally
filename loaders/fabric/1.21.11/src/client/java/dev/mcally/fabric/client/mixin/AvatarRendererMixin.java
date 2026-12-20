package dev.mcally.fabric.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.mcally.fabric.client.McallyFabricClient;
import dev.mcally.fabric.client.RelationRenderState;
import dev.mcally.relation.Relation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    @Inject(
            method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("TAIL")
    )
    private void mcally$resolveRelation(Avatar entity, AvatarRenderState state, float partialTicks, CallbackInfo ci) {
        Relation relation = entity instanceof Player player
                ? McallyFabricClient.STORE.relationOf(player.getScoreboardName())
                : Relation.NEUTRAL;
        ((RelationRenderState) state).mcally$setRelation(relation);
    }

    @Inject(
            method = "submitNameTag(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
            at = @At("TAIL")
    )
    private void mcally$submitRelationLine(
            AvatarRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
            CameraRenderState camera, CallbackInfo ci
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
        int offset = state.showExtraEars ? -10 : 0;
        poseStack.pushPose();
        poseStack.translate(0.0F, lift, 0.0F);
        submitNodeCollector.submitNameTag(
                poseStack, state.nameTagAttachment, offset, line, !state.isDiscrete, state.lightCoords,
                state.distanceToCameraSq, camera);
        poseStack.popPose();
    }
}
