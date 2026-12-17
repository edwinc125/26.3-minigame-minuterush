package com.edwinc125.minuterush.game;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;

/** A surveyed arena location in the world of match seed {@code seed}, with what the survey found and its score. */
record ArenaCandidate(long seed, BlockPos center, ArenaSurvey<Holder<Biome>> survey, ArenaCandidateScore score) {}
