package dev.warseals.model;

import java.util.UUID;

/** What a seal item says about itself. */
public record SealData(SealType type, Tier tier, UUID owner) { }
