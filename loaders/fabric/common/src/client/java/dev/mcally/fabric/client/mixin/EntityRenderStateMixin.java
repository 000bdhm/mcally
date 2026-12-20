package dev.mcally.fabric.client.mixin;

import dev.mcally.fabric.client.RelationRenderState;
import dev.mcally.relation.Relation;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(EntityRenderState.class)
public class EntityRenderStateMixin implements RelationRenderState {
    @Unique
    private Relation mcally$relation = Relation.NEUTRAL;

    @Override
    public Relation mcally$getRelation() {
        return mcally$relation;
    }

    @Override
    public void mcally$setRelation(Relation relation) {
        this.mcally$relation = relation;
    }
}
