package dev.dogbreeds.neoforge;

import dev.dogbreeds.core.Bite.BedBlock;
import dev.dogbreeds.core.Bite.Place;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;

/** Where dogs, owners and beds are, as the rules in the core ask for it. */
final class NeoForgePlaces {
    private NeoForgePlaces() {}

    static Place placeOf(Entity entity) {
        return new Place(entity.getX(), entity.getY(), entity.getZ());
    }

    /**
     * A dog of a world that was closed counts as gone: the mod lives longer than one server in single player. So does a dog
     * that the game refused because another one has its UUID: EntityJoinLevelEvent comes before that, and the game never
     * marks such a dog as removed. A dog in a chunk that is about to unload is not gone: the game doesn't find it by its
     * UUID then, but the same dog can come back without a new EntityJoinLevelEvent.
     */
    static boolean isGone(Wolf dog, MinecraftServer server) {
        return dog.isRemoved() || !(dog.level() instanceof ServerLevel level) || level.getServer() != server
                || isAnotherDogInItsPlace(level.getEntity(dog.getUUID()), dog);
    }

    private static boolean isAnotherDogInItsPlace(Entity found, Wolf dog) {
        return found != null && found != dog;
    }

    /** False for a dog that the game refused, and while its chunk is about to unload. */
    static boolean isFoundInItsWorld(Wolf dog, ServerLevel level) {
        return level.getEntity(dog.getUUID()) == dog;
    }

    /** The dog's owner, if online, alive and in the dog's world. */
    static Optional<LivingEntity> ownerBeside(Wolf dog) {
        // OwnableEntity.getOwner looks in every dimension (ServerLevel.getEntityInAnyDimension).
        return Optional.ofNullable(dog.getOwner()).filter(owner -> owner.isAlive() && owner.level() == dog.level());
    }

    /** Both blocks of the bed this one lies in. Empty when it does not sleep. */
    static List<BedBlock> bedOf(LivingEntity sleeper) {
        return sleeper.getSleepingPos().map(lying -> bedAt(sleeper.level(), lying)).orElse(List.of());
    }

    private static List<BedBlock> bedAt(Level level, BlockPos lying) {
        var state = level.getBlockState(lying);
        // A mod's bed may have one block only.
        if (!state.hasProperty(AbstractBedBlock.PART) || !state.hasProperty(AbstractBedBlock.FACING)) {
            return List.of(blockAt(lying));
        }
        var towardsHead = state.getValue(AbstractBedBlock.FACING);
        boolean isHead = state.getValue(AbstractBedBlock.PART) == BedPart.HEAD;
        return List.of(blockAt(lying), blockAt(lying.relative(isHead ? towardsHead.getOpposite() : towardsHead)));
    }

    private static BedBlock blockAt(BlockPos place) {
        return new BedBlock(place.getX(), place.getY(), place.getZ());
    }
}
