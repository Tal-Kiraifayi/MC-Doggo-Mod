package dev.dogbreeds.core;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/** Durable storage for slot data that cannot be delivered when its wolf leaves the world. */
public record DogInventoryRecovery(Path world, UUID wolfId, byte[] data, String reason) {
    public Path save() throws IOException {
        Path folder = Files.createDirectories(world.resolve("doggo-transfer-backups").resolve("bring-it"));
        Path temporary = Files.createTempFile(folder, wolfId + "-", ".tmp");
        Path destination = temporary.resolveSibling(temporary.getFileName().toString().replace(".tmp", ".dat"));
        try {
            Files.write(temporary, data);
            try {
                return Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException expected) {
                return Files.move(temporary, destination);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
