package com.helpdeskpro.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import com.helpdeskpro.HelpdeskProApplication;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatException;

/** The generator, run into a temporary folder: it never touches data/. */
class DemoDataGeneratorTests {

	/** Everything but the dates, which are relative to the generation time. */
	private static final String CONTENT = """
			select t.id, t.title, t.description, t.status, t.priority, t.requester_email, t.resolution,
				c.name, te.email, (select listagg(g.name, ',') within group (order by g.name)
					from ticket_tag tt join tag g on g.id = tt.tag_id where tt.ticket_id = t.id)
			from ticket t left join category c on c.id = t.category_id left join technician te on te.id = t.technician_id
			order by t.id""";

	@TempDir
	private Path directory;

	@Test
	void regenerationReproducesTheVersionedContent() throws Exception {
		Path output = this.directory.resolve("out").resolve("helpdesk.mv.db");
		generate(output, false).close();

		assertThat(output).isRegularFile();
		assertThat(this.directory.resolve("out")).isDirectoryNotContaining("glob:**.tmp");
		Path generated = this.directory.resolve("copy").resolve("helpdesk");
		Files.createDirectories(generated.getParent());
		Files.copy(output, Path.of(generated + ".mv.db"));
		Path versioned = this.directory.resolve("versioned").resolve("helpdesk");
		Files.createDirectories(versioned.getParent());
		Files.copy(DemoDatabaseTests.VERSIONED_DEMO, Path.of(versioned + ".mv.db"));

		assertThat(content(generated)).hasSize(80).isEqualTo(content(versioned));
	}

	@Test
	void existingOutputIsNotReplacedWithoutExplicitConsent() throws Exception {
		Path output = this.directory.resolve("helpdesk.mv.db");
		Files.writeString(output, "previous demo");

		assertThatException().isThrownBy(() -> generate(output, false))
			.withStackTraceContaining("already exists");
		assertThat(output).hasContent("previous demo");
	}

	private ConfigurableApplicationContext generate(Path output, boolean replace) {
		return new SpringApplicationBuilder(HelpdeskProApplication.class).web(WebApplicationType.NONE)
			.profiles("demo-generator")
			.listeners(new DemoDatabaseInstaller())
			.run("--spring.config.location=classpath:/application.properties",
					"--helpdesk.database.runtime-path="
							+ DemoDatabaseTests.urlPath(this.directory.resolve("generation").resolve("helpdesk")),
					"--helpdesk.database.demo-path=" + DemoDatabaseTests.urlPath(this.directory.resolve("none")),
					"--helpdesk.demo-generator.output=" + DemoDatabaseTests.urlPath(output),
					"--helpdesk.demo-generator.replace=" + replace);
	}

	private static List<String> content(Path database) throws SQLException {
		List<String> rows = new ArrayList<>();
		try (Connection connection = DemoDatabaseTests.open(database);
				Statement statement = connection.createStatement();
				ResultSet result = statement.executeQuery(CONTENT)) {
			while (result.next()) {
				StringBuilder row = new StringBuilder();
				for (int column = 1; column <= 10; column++) {
					row.append(result.getString(column)).append('|');
				}
				rows.add(row.toString());
			}
		}
		return rows;
	}

}
