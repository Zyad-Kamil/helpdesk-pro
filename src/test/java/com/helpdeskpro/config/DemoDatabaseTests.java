package com.helpdeskpro.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

import com.helpdeskpro.HelpdeskProApplication;
import com.helpdeskpro.dto.CategoryRequest;
import com.helpdeskpro.dto.TicketRequest;
import com.helpdeskpro.entity.TicketPriority;
import com.helpdeskpro.service.CategoryService;
import com.helpdeskpro.service.DashboardService;
import com.helpdeskpro.service.TechnicianService;
import com.helpdeskpro.service.TicketService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The versioned demo database: its content, and how it behaves on first start. Every test works on a copy;
 * the versioned file itself is only read, and checked to be unchanged at the end.
 */
class DemoDatabaseTests {

	static final Path VERSIONED_DEMO = Path.of("data", "demo", "helpdesk.mv.db");

	private static String versionedHash;

	@TempDir
	private Path directory;

	private Path demo;

	@BeforeAll
	static void rememberVersionedFile() throws IOException {
		assertThat(VERSIONED_DEMO).as("versioned demo database").isRegularFile();
		versionedHash = sha256(VERSIONED_DEMO);
	}

	@AfterAll
	static void versionedFileIsUntouched() throws IOException {
		assertThat(sha256(VERSIONED_DEMO)).isEqualTo(versionedHash);
		assertThat(VERSIONED_DEMO.resolveSibling("helpdesk.trace.db")).doesNotExist();
		assertThat(VERSIONED_DEMO.resolveSibling("helpdesk.lock.db")).doesNotExist();
	}

	@BeforeEach
	void copyDemo() throws IOException {
		Files.createDirectories(this.directory.resolve("demo"));
		this.demo = this.directory.resolve("demo").resolve("helpdesk");
		Files.copy(VERSIONED_DEMO, Path.of(this.demo + ".mv.db"));
	}

	// --- Content, read with plain JDBC ---

	@Test
	void containsTheExpectedQuantities() throws SQLException {
		try (Connection connection = open(this.demo)) {
			assertThat(count(connection, "select count(*) from ticket")).isEqualTo(80);
			assertThat(count(connection, "select count(*) from technician")).isEqualTo(10);
			assertThat(count(connection, "select count(*) from technician_profile")).isEqualTo(10);
			assertThat(count(connection, "select count(*) from category")).isEqualTo(8);
			assertThat(count(connection, "select count(*) from tag")).isEqualTo(15);
			assertThat(text(connection, "select h2version()")).isEqualTo("2.5.252");
		}
	}

	@Test
	void coversEveryStatusPriorityAndAssignmentCase() throws SQLException {
		try (Connection connection = open(this.demo)) {
			for (String status : List.of("OPEN", "IN_PROGRESS", "RESOLVED", "CLOSED")) {
				assertThat(count(connection, "select count(*) from ticket where status = '" + status + "'"))
					.as(status).isPositive();
			}
			for (TicketPriority priority : TicketPriority.values()) {
				assertThat(count(connection, "select count(*) from ticket where priority = '" + priority + "'"))
					.as(priority.name()).isPositive();
			}
			assertThat(count(connection, "select count(*) from ticket where technician_id is null")).isPositive();
			assertThat(count(connection, "select count(*) from ticket where technician_id is not null")).isPositive();
			assertThat(count(connection, "select count(*) from technician where active")).isEqualTo(8);
			assertThat(count(connection, "select count(*) from technician where not active")).isEqualTo(2);
			assertThat(count(connection, "select count(*) from ticket where category_id is null")).isPositive();
		}
	}

	@Test
	void respectsTheBusinessRules() throws SQLException {
		try (Connection connection = open(this.demo)) {
			// Unassigned tickets are only open ones
			assertThat(count(connection,
					"select count(*) from ticket where technician_id is null and status <> 'OPEN'")).isZero();
			// In progress: always an active technician; inactive technicians only keep finished tickets
			assertThat(count(connection, "select count(*) from ticket t join technician te on te.id = t.technician_id "
					+ "where t.status in ('OPEN', 'IN_PROGRESS') and not te.active")).isZero();
			// Resolved and closed tickets have a solution and a resolution date after their creation
			assertThat(count(connection, "select count(*) from ticket where status in ('RESOLVED', 'CLOSED') and "
					+ "(resolution is null or trim(resolution) = '' or resolved_at is null "
					+ "or resolved_at <= created_at)")).isZero();
			assertThat(count(connection, "select count(*) from ticket where status in ('OPEN', 'IN_PROGRESS') "
					+ "and (resolution is not null or resolved_at is not null)")).isZero();
			// Dates are consistent and not in the future of the generation
			assertThat(count(connection, "select count(*) from ticket where updated_at < created_at")).isZero();
			assertThat(count(connection, "select count(*) from ticket where resolved_at > updated_at "
					+ "and status = 'RESOLVED'")).isZero();
		}
	}

	@Test
	void relationshipsAreFilled() throws SQLException {
		try (Connection connection = open(this.demo)) {
			// 1-1: one profile per technician
			assertThat(count(connection, "select count(distinct technician_id) from technician_profile")).isEqualTo(10);
			// 1-N: every technician and every category has tickets
			assertThat(count(connection, "select count(*) from technician te where not exists "
					+ "(select 1 from ticket t where t.technician_id = te.id)")).isZero();
			assertThat(count(connection, "select count(*) from category c where not exists "
					+ "(select 1 from ticket t where t.category_id = c.id)")).isZero();
			// N-N: every tag is used, most tickets carry several tags
			assertThat(count(connection, "select count(*) from tag g where not exists "
					+ "(select 1 from ticket_tag tt where tt.tag_id = g.id)")).isZero();
			assertThat(count(connection, "select count(*) from ticket_tag")).isGreaterThan(80);
		}
	}

	@Test
	void datesSpanSeveralWeeksWithMetAndMissedDeadlines() throws SQLException {
		try (Connection connection = open(this.demo)) {
			List<LocalDateTime> created = new ArrayList<>();
			int met = 0;
			int missed = 0;
			try (Statement statement = connection.createStatement();
					ResultSet rows = statement.executeQuery("select created_at, resolved_at, priority from ticket")) {
				while (rows.next()) {
					LocalDateTime createdAt = rows.getObject(1, LocalDateTime.class);
					LocalDateTime resolvedAt = rows.getObject(2, LocalDateTime.class);
					created.add(createdAt);
					if (resolvedAt != null) {
						Duration target = TicketPriority.valueOf(rows.getString(3)).getResolutionTarget();
						if (resolvedAt.isAfter(createdAt.plus(target))) {
							missed++;
						}
						else {
							met++;
						}
					}
				}
			}
			LocalDateTime first = created.stream().min(LocalDateTime::compareTo).orElseThrow();
			LocalDateTime last = created.stream().max(LocalDateTime::compareTo).orElseThrow();
			assertThat(Duration.between(first, last)).isGreaterThan(Duration.ofDays(28));
			assertThat(met).isGreaterThan(missed).isPositive();
			assertThat(missed).isPositive();
		}
	}

	@Test
	void containsOnlyFictitiousContactsAndSimilarHistoricalIncidents() throws SQLException {
		try (Connection connection = open(this.demo)) {
			assertThat(count(connection,
					"select count(*) from technician where email not like '%@helpdesk-demo.example'")).isZero();
			assertThat(count(connection, "select count(*) from ticket where requester_email not like '%@example.com'"))
				.isZero();
			// Smart Triage needs history: incidents reported several times, already solved at least twice
			assertThat(count(connection, "select count(*) from (select title from ticket group by title "
					+ "having count(*) >= 3 and sum(case when status in ('RESOLVED', 'CLOSED') then 1 else 0 end) >= 2)"))
				.isGreaterThanOrEqualTo(5);
		}
	}

	// --- Behavior on start, with the installer ---

	@Test
	void firstStartWithoutRuntimeDatabaseUsesTheDemoData() throws IOException {
		Path runtime = this.directory.resolve("runtime").resolve("helpdesk");
		String demoHash = sha256(Path.of(this.demo + ".mv.db"));

		try (ConfigurableApplicationContext context = start(this.demo, runtime)) {
			assertThat(context.getBean(TicketService.class).findAll()).hasSize(80);
			assertThat(context.getBean(TechnicianService.class).findAll()).hasSize(10);
			assertThat(context.getBean(DashboardService.class).compute().totalTickets()).isEqualTo(80);
		}
		assertThat(Path.of(runtime + ".mv.db")).isRegularFile();
		assertThat(sha256(Path.of(this.demo + ".mv.db"))).isEqualTo(demoHash);
	}

	@Test
	void localChangesPersistAfterRestartAndNeverReachTheDemoDatabase() throws IOException {
		Path runtime = this.directory.resolve("runtime").resolve("helpdesk");
		String demoHash = sha256(Path.of(this.demo + ".mv.db"));

		try (ConfigurableApplicationContext context = start(this.demo, runtime)) {
			context.getBean(TicketService.class)
				.create(new TicketRequest("Local ticket", "Local change", "Local User", "local@example.com", null));
			context.getBean(CategoryService.class).create(new CategoryRequest("Locale", null));
		}
		try (ConfigurableApplicationContext context = start(this.demo, runtime)) {
			assertThat(context.getBean(TicketService.class).findAll()).hasSize(81);
			assertThat(context.getBean(CategoryService.class).findAll()).hasSize(9);
		}
		assertThat(sha256(Path.of(this.demo + ".mv.db"))).isEqualTo(demoHash);
		try (Connection connection = open(this.demo)) {
			assertThat(count(connection, "select count(*) from ticket")).isEqualTo(80);
		}
		catch (SQLException ex) {
			throw new IllegalStateException(ex);
		}
	}

	@Test
	void existingRuntimeDatabaseIsNeverOverwritten() throws IOException {
		Path runtime = this.directory.resolve("runtime").resolve("helpdesk");
		// A personal database made before the demo database existed
		try (ConfigurableApplicationContext context = start(this.directory.resolve("absent"), runtime)) {
			context.getBean(CategoryService.class).create(new CategoryRequest("Personnelle", null));
		}
		String runtimeHash = sha256(Path.of(runtime + ".mv.db"));

		try (ConfigurableApplicationContext context = start(this.demo, runtime)) {
			assertThat(context.getBean(TicketService.class).findAll()).isEmpty();
			assertThat(context.getBean(CategoryService.class).findAll()).singleElement()
				.satisfies((category) -> assertThat(category.name()).isEqualTo("Personnelle"));
		}
		assertThat(this.directory.resolve("runtime")).isDirectoryNotContaining("glob:**.tmp");
		assertThat(runtimeHash).isNotEmpty();
	}

	// --- Helpers ---

	static ConfigurableApplicationContext start(Path demo, Path runtime) {
		return new SpringApplicationBuilder(HelpdeskProApplication.class).web(WebApplicationType.NONE)
			.listeners(new DemoDatabaseInstaller())
			.run("--spring.config.location=classpath:/application.properties",
					"--" + DemoDatabaseInstaller.DEMO_PATH_PROPERTY + "=" + urlPath(demo),
					"--" + DemoDatabaseInstaller.RUNTIME_PATH_PROPERTY + "=" + urlPath(runtime));
	}

	static Connection open(Path database) throws SQLException {
		return DriverManager.getConnection("jdbc:h2:file:" + urlPath(database) + ";IFEXISTS=TRUE", "sa", "");
	}

	static long count(Connection connection, String sql) throws SQLException {
		try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(sql)) {
			rows.next();
			return rows.getLong(1);
		}
	}

	private static String text(Connection connection, String sql) throws SQLException {
		try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(sql)) {
			rows.next();
			return rows.getString(1);
		}
	}

	static String urlPath(Path path) {
		return path.toAbsolutePath().toString().replace('\\', '/');
	}

	static String sha256(Path file) throws IOException {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
