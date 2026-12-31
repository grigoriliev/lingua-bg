package eu.ideya.lingua.bg.audit;

import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class AuditCallerTest {
	@ParameterizedTest
	@EnumSource
	void exportedContracts(Launch launch, @TempDir Path work) throws Exception {
		launch.checkCaller(work);
	}
}
