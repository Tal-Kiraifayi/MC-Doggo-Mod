package dev.dogbreeds.paper;

import dev.dogbreeds.core.Bite.BedBlock;
import dev.dogbreeds.core.Bite.Place;
import java.util.List;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.block.data.type.Bed;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;

/** Where dogs, owners and beds are, as the rules in the core ask for it. */
final class PaperPlaces {
    private PaperPlaces() {}

    static Place placeOf(Entity entity) {
        var feet = entity.getLocation();
        return new Place(feet.getX(), feet.getY(), feet.getZ());
    }

    /** The dog's owner, if online, alive and in the dog's world. */
    static Optional<Player> ownerBeside(Wolf dog) {
        return Optional.ofNullable(dog.getOwnerUniqueId()).map(Bukkit::getPlayer)
                .filter(owner -> !owner.isDead() && owner.getWorld().equals(dog.getWorld()));
    }

    /** Both blocks of the bed this player lies in. */
    static List<BedBlock> bedOf(Player sleeper) {
        // A sleeper lies inside the bed's block. Player.getBedLocation would name the respawn point instead.
        var lying = sleeper.getLocation().getBlock();
        var here = new BedBlock(lying.getX(), lying.getY(), lying.getZ());
        if (!(lying.getBlockData() instanceof Bed bed)) {
            return List.of(here);
        }
        var towardsHead = bed.getFacing();
        var other = lying.getRelative(bed.getPart() == Bed.Part.HEAD ? towardsHead.getOppositeFace() : towardsHead);
        return List.of(here, new BedBlock(other.getX(), other.getY(), other.getZ()));
    }
}
