package com.edwinc125.minuterush.game;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * Surveys the terrain a match seed will generate, without a level and without loading chunks. The noise and
 * structure placement state are built from the seed exactly as the match level will build them (it reuses the
 * overworld's chunk generator), so a location surveyed here looks the same once the match level generates it.
 */
final class ArenaSurveyor {
	/** Biome sample spacing in blocks; 16 gives ~9000 samples for a 1500-block border. */
	static final int SURVEY_STEP = 16;
	/** Samples this close to the centre (Chebyshev, in blocks) decide whether players can spawn there. */
	static final int CENTER_RADIUS = 32;

	private final long seed;
	private final ChunkGenerator generator;
	private final BiomeSource source;
	private final RandomState randomState;
	private final ChunkGeneratorStructureState structureState;
	private final LevelHeightAccessor heightAccessor;
	private final List<StructureSet> allSets;
	private final List<StructureSet> villageSets;

	private ArenaSurveyor(long seed, ChunkGenerator generator, RandomState randomState,
			ChunkGeneratorStructureState structureState, LevelHeightAccessor heightAccessor) {
		this.seed = seed;
		this.generator = generator;
		this.source = generator.getBiomeSource();
		this.randomState = randomState;
		this.structureState = structureState;
		this.heightAccessor = heightAccessor;
		this.allSets = structureState.possibleStructureSets().stream().map(Holder::value).toList();
		this.villageSets = allSets.stream()
			.filter(set -> set.structures().stream().anyMatch(entry -> entry.structure().is(StructureTags.VILLAGE)))
			.toList();
	}

	/** Builds the survey state for {@code seed} from the overworld's generator. Server thread. */
	static ArenaSurveyor forSeed(MinecraftServer server, long seed) {
		var overworld = server.overworld();
		ChunkGenerator generator = overworld.getChunkSource().getGenerator();
		NoiseGeneratorSettings settings = generator instanceof NoiseBasedChunkGenerator noise
			? noise.generatorSettings().value()
			: server.registryAccess().lookupOrThrow(Registries.NOISE_SETTINGS)
				.getOrThrow(NoiseGeneratorSettings.OVERWORLD).value();
		RandomState randomState = RandomState.create(
			server.registryAccess().lookupOrThrow(Registries.NOISE), seed, settings);
		ChunkGeneratorStructureState structureState = generator.createState(
			server.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET), randomState, seed);
		// The match level uses the overworld dimension type, so the overworld has the same height range.
		return new ArenaSurveyor(seed, generator, randomState, structureState, overworld);
	}

	long seed() {
		return seed;
	}

	/**
	 * Samples biomes, surface water and predicted structures in a square of half-size {@code radius} around
	 * {@code center} on a background worker. Completes with null if the location is rejected.
	 */
	CompletableFuture<ArenaCandidate> evaluate(BlockPos center, int radius) {
		int cx = center.getX();
		int cz = center.getZ();
		int quartY = QuartPos.fromBlock(256);
		return CompletableFuture.supplyAsync(() -> {
			BiomeResolver resolver = source.createUncachedResolver(randomState);
			ArenaSurvey<Holder<Biome>> next = new ArenaSurvey<>();
			int waterSamples = 0;
			int totalSamples = 0;
			int centerWater = 0;
			int centerSamples = 0;
			for (int dx = -radius; dx <= radius; dx += SURVEY_STEP) {
				for (int dz = -radius; dz <= radius; dz += SURVEY_STEP) {
					int x = cx + dx;
					int z = cz + dz;
					Holder<Biome> biome = resolver.getNoiseBiome(QuartPos.fromBlock(x), quartY, QuartPos.fromBlock(z));
					next.addBiomeSample(biome, dx, dz);
					int top = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, heightAccessor, randomState);
					NoiseColumn column = generator.getBaseColumn(x, z, heightAccessor, randomState);
					boolean water = column.getBlock(top - 1).getFluidState().is(FluidTags.WATER);
					if (water) {
						waterSamples++;
					}
					totalSamples++;
					if (ArenaSurvey.distance(dx, dz) <= CENTER_RADIUS) {
						centerSamples++;
						if (water) {
							centerWater++;
						}
					}
				}
			}
			next.markBiomesScanned();
			findNearestVillage(next, villageSets, structureState, resolver, cx, cz, radius, quartY);
			findUndergroundStructure(next, allSets, structureState, resolver, cx, cz, radius,
				"ancient-city", BuiltinStructures.ANCIENT_CITY, -48);
			findUndergroundStructure(next, allSets, structureState, resolver, cx, cz, radius,
				"trial-chambers", BuiltinStructures.TRIAL_CHAMBERS, -24);
			next.markStructuresScanned();
			int structureCount = countPotentialStructures(allSets, structureState, resolver, cx, cz, radius, quartY);
			return ArenaCandidateScore.fromSamples(next.biomeDiversity(), structureCount,
				waterSamples, totalSamples, centerWater, centerSamples)
				.map(score -> new ArenaCandidate(seed, center, next, score))
				.orElse(null);
		}, Util.backgroundExecutor());
	}

	private static int countPotentialStructures(List<StructureSet> sets, ChunkGeneratorStructureState state,
			BiomeResolver resolver, int cx, int cz, int radius, int quartY) {
		int count = 0;
		for (StructureSet set : sets) {
			if (!(set.placement() instanceof RandomSpreadStructurePlacement spread)) {
				continue;
			}
			int spacing = spread.spacing();
			int minX = Math.floorDiv((cx - radius) >> 4, spacing);
			int maxX = Math.floorDiv((cx + radius) >> 4, spacing);
			int minZ = Math.floorDiv((cz - radius) >> 4, spacing);
			int maxZ = Math.floorDiv((cz + radius) >> 4, spacing);
			for (int regionX = minX; regionX <= maxX; regionX++) {
				for (int regionZ = minZ; regionZ <= maxZ; regionZ++) {
					ChunkPos chunk = spread.getPotentialStructureChunk(state.getLevelSeed(),
						regionX * spacing, regionZ * spacing);
					if (ArenaSurvey.distance(chunk.getMiddleBlockX() - cx, chunk.getMiddleBlockZ() - cz) > radius
							|| !spread.isStructureChunk(state, chunk.x(), chunk.z())) {
						continue;
					}
					Holder<Biome> biome = resolver.getNoiseBiome(QuartPos.fromBlock(chunk.getMiddleBlockX()),
						quartY, QuartPos.fromBlock(chunk.getMiddleBlockZ()));
					if (set.structures().stream()
							.anyMatch(entry -> entry.structure().value().biomes().contains(biome))) {
						count++;
					}
				}
			}
		}
		return count;
	}

	// Candidate positions and a representative underground biome are predictions, not proof of generated structures.
	private static void findUndergroundStructure(ArenaSurvey<Holder<Biome>> survey, List<StructureSet> sets,
			ChunkGeneratorStructureState state, BiomeResolver resolver, int cx, int cz, int radius,
			String id, ResourceKey<Structure> key, int y) {
		for (StructureSet set : sets) {
			if (!(set.placement() instanceof RandomSpreadStructurePlacement spread)
					|| set.structures().stream().noneMatch(entry -> entry.structure().is(key))) continue;
			int spacing = spread.spacing();
			int minX = Math.floorDiv((cx - radius) >> 4, spacing);
			int maxX = Math.floorDiv((cx + radius) >> 4, spacing);
			int minZ = Math.floorDiv((cz - radius) >> 4, spacing);
			int maxZ = Math.floorDiv((cz + radius) >> 4, spacing);
			for (int x = minX; x <= maxX; x++) {
				for (int z = minZ; z <= maxZ; z++) {
					ChunkPos chunk = spread.getPotentialStructureChunk(state.getLevelSeed(), x * spacing, z * spacing);
					int dx = chunk.getMiddleBlockX() - cx, dz = chunk.getMiddleBlockZ() - cz;
					if (ArenaSurvey.distance(dx, dz) > radius || !spread.isStructureChunk(state, chunk.x(), chunk.z())) continue;
					Holder<Biome> biome = resolver.getNoiseBiome(QuartPos.fromBlock(chunk.getMiddleBlockX()),
						QuartPos.fromBlock(y), QuartPos.fromBlock(chunk.getMiddleBlockZ()));
					if (set.structures().stream().anyMatch(entry -> entry.structure().is(key)
							&& entry.structure().value().biomes().contains(biome))) {
						survey.recordStructure(id, dx, dz);
					}
				}
			}
		}
	}

	/**
	 * Predicts the nearest village the way world generation places them: each spacing x spacing chunk region
	 * has one seed-determined candidate chunk, which gets a village if a village type in the set accepts the
	 * biome there. Runs on the survey worker thread. Unlike /locate it does not load chunks; the trade-off is
	 * that it can't see a village that later fails to fit the terrain, which is rare.
	 */
	private static void findNearestVillage(ArenaSurvey<Holder<Biome>> survey, List<StructureSet> villageSets,
			ChunkGeneratorStructureState structureState, BiomeResolver resolver, int cx, int cz, int radius,
			int quartY) {
		long seed = structureState.getLevelSeed();
		int bestDx = 0;
		int bestDz = 0;
		int best = ArenaSurvey.NONE;
		for (StructureSet set : villageSets) {
			if (!(set.placement() instanceof RandomSpreadStructurePlacement spread)) {
				continue;
			}
			int spacing = spread.spacing();
			int minRegionX = Math.floorDiv((cx - radius) >> 4, spacing);
			int maxRegionX = Math.floorDiv((cx + radius) >> 4, spacing);
			int minRegionZ = Math.floorDiv((cz - radius) >> 4, spacing);
			int maxRegionZ = Math.floorDiv((cz + radius) >> 4, spacing);
			for (int regionX = minRegionX; regionX <= maxRegionX; regionX++) {
				for (int regionZ = minRegionZ; regionZ <= maxRegionZ; regionZ++) {
					ChunkPos candidate = spread.getPotentialStructureChunk(seed, regionX * spacing, regionZ * spacing);
					int dx = candidate.getMiddleBlockX() - cx;
					int dz = candidate.getMiddleBlockZ() - cz;
					int distance = ArenaSurvey.distance(dx, dz);
					if (distance > radius || distance >= best
							|| !spread.isStructureChunk(structureState, candidate.x(), candidate.z())) {
						continue;
					}
					Holder<Biome> biome = resolver.getNoiseBiome(QuartPos.fromBlock(candidate.getMiddleBlockX()),
						quartY, QuartPos.fromBlock(candidate.getMiddleBlockZ()));
					if (set.structures().stream().anyMatch(entry -> entry.structure().value().biomes().contains(biome))) {
						best = distance;
						bestDx = dx;
						bestDz = dz;
					}
				}
			}
		}
		if (best == ArenaSurvey.NONE) {
			survey.markNoVillage();
		} else {
			survey.setVillageOffset(bestDx, bestDz);
		}
	}

}
