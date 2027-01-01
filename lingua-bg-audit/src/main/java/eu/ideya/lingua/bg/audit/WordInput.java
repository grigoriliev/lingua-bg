package eu.ideya.lingua.bg.audit;

sealed interface WordInput permits StressInput, ProjectedInput {
	/** Returns the effective extraction configuration digest for profile runs only. */
	String visit(ArtifactPass file, StressCounts counts) throws StressException;
}
