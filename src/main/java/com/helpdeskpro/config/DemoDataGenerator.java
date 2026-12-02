package com.helpdeskpro.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import javax.sql.DataSource;

import com.helpdeskpro.dto.CategoryRequest;
import com.helpdeskpro.dto.TagRequest;
import com.helpdeskpro.dto.TechnicianProfileRequest;
import com.helpdeskpro.dto.TechnicianRequest;
import com.helpdeskpro.dto.TicketRequest;
import com.helpdeskpro.dto.TicketStatusRequest;
import com.helpdeskpro.entity.TicketPriority;
import com.helpdeskpro.entity.TicketStatus;
import com.helpdeskpro.service.CategoryService;
import com.helpdeskpro.service.TagService;
import com.helpdeskpro.service.TechnicianProfileService;
import com.helpdeskpro.service.TechnicianService;
import com.helpdeskpro.service.TicketService;
import com.zaxxer.hikari.HikariDataSource;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Builds the versioned demo database ({@code data/demo/helpdesk.mv.db}) with fictitious data.
 * <p>
 * Only active with the {@code demo-generator} profile, which also disables the web server: it is never part of
 * a normal start and no route can reach it. Run it with
 * {@code .\mvnw.cmd clean spring-boot:run "-Dspring-boot.run.profiles=demo-generator"}.
 * <p>
 * Every record goes through the services, so all business rules apply (transitions, active technicians,
 * mandatory solution, uniqueness...). Only the dates are adjusted afterwards with SQL: the entity sets
 * {@code createdAt} itself and has no setter, while the demo needs tickets spread over several weeks. The
 * content is reproducible (fixed random seed); dates are relative to the generation time.
 */
@Component
@Profile("demo-generator")
public class DemoDataGenerator implements ApplicationRunner {

	static final int TICKETS = 80;

	private static final long SEED = 20261130L;

	private static final Log logger = LogFactory.getLog(DemoDataGenerator.class);

	private final TicketService ticketService;

	private final TechnicianService technicianService;

	private final TechnicianProfileService profileService;

	private final CategoryService categoryService;

	private final TagService tagService;

	private final JdbcTemplate jdbcTemplate;

	private final DataSource dataSource;

	private final String databaseUrl;

	private final Path generatedFile;

	private final Path output;

	private final boolean replace;

	public DemoDataGenerator(TicketService ticketService, TechnicianService technicianService,
			TechnicianProfileService profileService, CategoryService categoryService, TagService tagService,
			JdbcTemplate jdbcTemplate, DataSource dataSource, @Value("${spring.datasource.url}") String databaseUrl,
			@Value("${helpdesk.database.runtime-path}") String generationPath,
			@Value("${helpdesk.demo-generator.output}") String output,
			@Value("${helpdesk.demo-generator.replace:false}") boolean replace) {
		this.ticketService = ticketService;
		this.technicianService = technicianService;
		this.profileService = profileService;
		this.categoryService = categoryService;
		this.tagService = tagService;
		this.jdbcTemplate = jdbcTemplate;
		this.dataSource = dataSource;
		this.databaseUrl = databaseUrl;
		this.generatedFile = Path.of(generationPath + ".mv.db");
		this.output = Path.of(output);
		this.replace = replace;
	}

	@Override
	public void run(ApplicationArguments args) {
		if (Files.exists(this.output) && !this.replace) {
			throw new IllegalStateException(this.output.toAbsolutePath() + " already exists: add the argument "
					+ "--helpdesk.demo-generator.replace=true to regenerate it");
		}
		if (!this.ticketService.findAll().isEmpty() || !this.technicianService.findAll().isEmpty()) {
			throw new IllegalStateException("The generation database " + this.generatedFile.toAbsolutePath()
					+ " is not empty: delete it (or run \"mvnw clean\") first");
		}
		generate(LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES));
		closeAndCompact();
		publish();
	}

	// ------------------------------------------------------------------ generation

	void generate(LocalDateTime now) {
		Random random = new Random(SEED);

		List<Long> categories = new ArrayList<>();
		for (String[] category : CATEGORIES) {
			categories.add(this.categoryService.create(new CategoryRequest(category[0], category[1])).id());
		}
		List<Long> tags = new ArrayList<>();
		for (String tag : TAGS) {
			tags.add(this.tagService.create(new TagRequest(tag)).id());
		}
		List<Long> technicians = new ArrayList<>();
		for (Tech tech : TECHNICIANS) {
			long id = this.technicianService.create(new TechnicianRequest(tech.firstName(), tech.lastName(),
					tech.email())).id();
			this.profileService.create(id, new TechnicianProfileRequest(tech.phone(), tech.specialization(),
					tech.biography()));
			technicians.add(id);
		}

		List<Plan> plans = plan(random, now);
		for (Plan plan : plans) {
			createTicket(plan, categories, tags, technicians);
		}
		// Technicians who left: deactivated through the service, which checks they have no ticket in progress
		for (int i = 0; i < TECHNICIANS.size(); i++) {
			if (!TECHNICIANS.get(i).active()) {
				this.technicianService.setActive(technicians.get(i), false);
			}
		}
		logger.info("Demo data generated: " + plans.size() + " tickets, " + technicians.size() + " technicians, "
				+ categories.size() + " categories, " + tags.size() + " tags");
	}

	/** Decides, oldest first, what each ticket will look like. */
	private static List<Plan> plan(Random random, LocalDateTime now) {
		// Oldest tickets are mostly closed, the newest mostly open; a few swaps make it less regular
		List<TicketStatus> statuses = new ArrayList<>();
		statuses.addAll(Collections.nCopies(24, TicketStatus.CLOSED));
		statuses.addAll(Collections.nCopies(18, TicketStatus.RESOLVED));
		statuses.addAll(Collections.nCopies(16, TicketStatus.IN_PROGRESS));
		statuses.addAll(Collections.nCopies(22, TicketStatus.OPEN));
		for (int k = 0; k < 18; k++) {
			int i = random.nextInt(TICKETS - 6);
			Collections.swap(statuses, i, i + 1 + random.nextInt(5));
		}

		long spanMinutes = Duration.ofDays(45).toMinutes();
		List<Plan> plans = new ArrayList<>();
		int unassignedOpen = 0;
		for (int i = 0; i < TICKETS; i++) {
			Template template = TEMPLATES.get(random.nextInt(TEMPLATES.size()));
			Variant variant = template.variants().get(random.nextInt(template.variants().size()));
			TicketPriority priority = template.priorities().get(random.nextInt(template.priorities().size()));
			TicketStatus status = statuses.get(i);

			// Spread over 45 days, denser towards today; the newest ticket is about 20 minutes old
			double age = Math.pow((TICKETS - 1 - i) / (double) (TICKETS - 1), 1.5);
			LocalDateTime createdAt = now.minusMinutes(20 + (long) (spanMinutes * age) + random.nextInt(45));

			boolean assigned = status != TicketStatus.OPEN || random.nextInt(2) == 0;
			if (!assigned) {
				unassignedOpen++;
			}
			// A few new requests are not categorized yet
			boolean categorized = assigned || random.nextInt(3) != 0;

			LocalDateTime resolvedAt = null;
			String resolution = null;
			if (status == TicketStatus.RESOLVED || status == TicketStatus.CLOSED) {
				resolution = template.solutions().get(random.nextInt(template.solutions().size()));
				resolvedAt = resolutionDate(random, createdAt, priority, now);
			}
			LocalDateTime updatedAt = lastUpdate(random, status, assigned, createdAt, resolvedAt, now);
			Requester requester = REQUESTERS.get(random.nextInt(REQUESTERS.size()));
			plans.add(new Plan(template, variant, priority, status, requester, createdAt, updatedAt, resolvedAt,
					resolution, assigned, categorized, random.nextInt(100)));
		}
		logger.info(unassignedOpen + " open tickets left unassigned");
		return plans;
	}

	/** About seven resolutions out of ten meet the target of the priority, the others are late. */
	private static LocalDateTime resolutionDate(Random random, LocalDateTime createdAt, TicketPriority priority,
			LocalDateTime now) {
		long target = priority.getResolutionTarget().toMinutes();
		long available = Duration.between(createdAt, now).toMinutes() - 10;
		boolean late = random.nextInt(10) < 3;
		long minutes = late ? (long) (target * (1.15 + random.nextDouble() * 1.4))
				: (long) (target * (0.15 + random.nextDouble() * 0.75));
		if (minutes > available) {
			minutes = Math.max(5, (long) (available * (0.3 + random.nextDouble() * 0.5)));
		}
		return createdAt.plusMinutes(minutes);
	}

	private static LocalDateTime lastUpdate(Random random, TicketStatus status, boolean assigned,
			LocalDateTime createdAt, LocalDateTime resolvedAt, LocalDateTime now) {
		LocalDateTime candidate = switch (status) {
			case CLOSED -> resolvedAt.plusHours(4 + random.nextInt(44));
			case RESOLVED -> resolvedAt;
			case IN_PROGRESS -> createdAt.plusMinutes(30 + random.nextInt(20 * 60));
			case OPEN -> assigned ? createdAt.plusMinutes(10 + random.nextInt(80)) : createdAt;
		};
		LocalDateTime latest = now.minusMinutes(5);
		return candidate.isAfter(latest) ? (createdAt.isAfter(latest) ? createdAt : latest) : candidate;
	}

	private void createTicket(Plan plan, List<Long> categories, List<Long> tags, List<Long> technicians) {
		Requester requester = plan.requester();
		long id = this.ticketService.create(new TicketRequest(plan.variant().title(), plan.variant().description(),
				requester.name(), requester.email(), plan.priority())).id();
		if (plan.categorized()) {
			this.ticketService.assignCategory(id, categories.get(plan.template().category()));
		}
		for (int tag : plan.template().tags()) {
			this.ticketService.addTag(id, tags.get(tag));
		}
		if (plan.priority() == TicketPriority.CRITICAL) {
			this.ticketService.addTag(id, tags.get(TAG_URGENT));
		}
		if (plan.assigned()) {
			this.ticketService.assignTechnician(id, technicians.get(technician(plan)));
		}
		TicketStatus status = TicketStatus.OPEN;
		while (status != plan.status()) {
			status = status.next();
			this.ticketService.changeStatus(id, new TicketStatusRequest(status, plan.resolution()));
		}
		this.jdbcTemplate.update("update ticket set created_at = ?, updated_at = ?, resolved_at = ? where id = ?",
				plan.createdAt(), plan.updatedAt(), plan.resolvedAt(), id);
	}

	/**
	 * Specialist of the category. Technicians who have since left only appear on finished tickets, so that
	 * they can be deactivated (nobody may be deactivated with a ticket in progress).
	 */
	private static int technician(Plan plan) {
		int[] candidates = plan.template().technicians();
		int pick = candidates[plan.draw() % candidates.length];
		boolean finished = plan.status() == TicketStatus.RESOLVED || plan.status() == TicketStatus.CLOSED;
		if (!TECHNICIANS.get(pick).active() && !finished) {
			for (int candidate : candidates) {
				if (TECHNICIANS.get(candidate).active()) {
					return candidate;
				}
			}
			return 0;
		}
		return pick;
	}

	// ------------------------------------------------------------------ publication

	/**
	 * Closes the pool, then reopens the file alone to compact it: the published file is complete, closed and
	 * as small as possible.
	 */
	private void closeAndCompact() {
		if (this.dataSource instanceof HikariDataSource hikari) {
			hikari.close();
		}
		try (Connection connection = DriverManager.getConnection(this.databaseUrl, "sa", "");
				Statement statement = connection.createStatement()) {
			statement.execute("SHUTDOWN COMPACT");
		}
		catch (SQLException ex) {
			throw new IllegalStateException("Unable to compact the generated database", ex);
		}
	}

	private void publish() {
		try {
			Files.createDirectories(this.output.toAbsolutePath().getParent());
			Path partial = Files.createTempFile(this.output.toAbsolutePath().getParent(), "demo-", ".tmp");
			try {
				Files.copy(this.generatedFile, partial, StandardCopyOption.REPLACE_EXISTING);
				Files.move(partial, this.output, StandardCopyOption.REPLACE_EXISTING);
			}
			finally {
				Files.deleteIfExists(partial);
			}
			logger.info("Demo database written to " + this.output.toAbsolutePath() + " (" + Files.size(this.output)
					+ " bytes)");
		}
		catch (IOException ex) {
			throw new UncheckedIOException("Unable to write " + this.output, ex);
		}
	}

	// ------------------------------------------------------------------ fictitious data

	private record Tech(String firstName, String lastName, String email, String phone, String specialization,
			String biography, boolean active) {
	}

	private record Requester(String name, String email) {
	}

	private record Variant(String title, String description) {
	}

	/**
	 * A family of similar incidents: same category, technicians, tags and known solutions. Repeated
	 * occurrences give the history that a triage assistant can learn from.
	 */
	private record Template(int category, int[] technicians, int[] tags, List<TicketPriority> priorities,
			List<Variant> variants, List<String> solutions) {
	}

	private record Plan(Template template, Variant variant, TicketPriority priority, TicketStatus status,
			Requester requester, LocalDateTime createdAt, LocalDateTime updatedAt, LocalDateTime resolvedAt,
			String resolution, boolean assigned, boolean categorized, int draw) {
	}

	private static final String[][] CATEGORIES = {
			{ "Réseau", "Connectivité filaire et Wi-Fi, commutateurs, DNS et DHCP." },
			{ "VPN et accès distant", "Connexions depuis l'extérieur : client VPN, certificats, télétravail." },
			{ "Cybersécurité", "Hameçonnage, logiciels malveillants, alertes de sécurité." },
			{ "Impression", "Imprimantes, copieurs, scanners et files d'impression." },
			{ "Matériel", "Postes de travail, portables, écrans et périphériques." },
			{ "Logiciels", "Applications bureautiques et métier, licences, mises à jour." },
			{ "Messagerie", "Courrier électronique, calendriers et listes de diffusion." },
			{ "Comptes et accès", "Identifiants, mots de passe, double authentification et droits d'accès." } };

	private static final List<String> TAGS = List.of("urgent", "wifi", "vpn", "teletravail", "phishing", "malware",
			"imprimante", "scanner", "poste-de-travail", "ecran", "licence", "mise-a-jour", "outlook",
			"mot-de-passe", "mfa");

	private static final int TAG_URGENT = 0;

	private static final List<Tech> TECHNICIANS = List.of(
			new Tech("Léa", "Moreau", "lea.moreau@helpdesk-demo.example", "+33 1 00 00 00 01", "Réseaux et Wi-Fi",
					"Administre le réseau du siège et les bornes Wi-Fi.", true),
			new Tech("Samir", "Haddou", "samir.haddou@helpdesk-demo.example", "+33 1 00 00 00 02",
					"VPN et accès distant", "Référent du télétravail et des accès distants.", true),
			new Tech("Nora", "Petit", "nora.petit@helpdesk-demo.example", "+33 1 00 00 00 03", "Cybersécurité",
					"Analyse les alertes de sécurité et les signalements d'hameçonnage.", true),
			new Tech("Thomas", "Royer", "thomas.royer@helpdesk-demo.example", "+33 1 00 00 00 04",
					"Impression et périphériques", "Gère le parc d'imprimantes et de copieurs.", true),
			new Tech("Hugo", "Bernard", "hugo.bernard@helpdesk-demo.example", "+33 1 00 00 00 05",
					"Postes de travail", "Prépare et dépanne les postes fixes et portables.", true),
			new Tech("Julien", "Fabre", "julien.fabre@helpdesk-demo.example", "+33 1 00 00 00 06",
					"Applications métier", "Suit les licences et les mises à jour des logiciels.", true),
			new Tech("Camille", "Laurent", "camille.laurent@helpdesk-demo.example", "+33 1 00 00 00 07",
					"Messagerie et collaboration", "Administre la messagerie et les calendriers partagés.", true),
			new Tech("Inès", "Garnier", "ines.garnier@helpdesk-demo.example", "+33 1 00 00 00 08",
					"Gestion des identités", "Gère les comptes, les droits et la double authentification.", true),
			new Tech("Chloé", "Marchand", "chloe.marchand@helpdesk-demo.example", "+33 1 00 00 00 09",
					"Support de proximité", "Ancienne technicienne du support de proximité.", false),
			new Tech("Antoine", "Lefèvre", "antoine.lefevre@helpdesk-demo.example", "+33 1 00 00 00 10",
					"Infrastructure serveurs", "Ancien administrateur des serveurs et du VPN.", false));

	private static final List<Requester> REQUESTERS = List.of(
			new Requester("Claire Dubois", "claire.dubois@example.com"),
			new Requester("Marc Leroy", "marc.leroy@example.com"),
			new Requester("Sophie Martin", "sophie.martin@example.com"),
			new Requester("Paul Girard", "paul.girard@example.com"),
			new Requester("Julie Roux", "julie.roux@example.com"),
			new Requester("Karim Haddad", "karim.haddad@example.com"),
			new Requester("Émilie Fontaine", "emilie.fontaine@example.com"),
			new Requester("Lucas Perrin", "lucas.perrin@example.com"),
			new Requester("Manon Chevalier", "manon.chevalier@example.com"),
			new Requester("Yanis Benali", "yanis.benali@example.com"),
			new Requester("Sarah Lemoine", "sarah.lemoine@example.com"),
			new Requester("Nicolas Brun", "nicolas.brun@example.com"),
			new Requester("Alice Renaud", "alice.renaud@example.com"),
			new Requester("Maxime Colin", "maxime.colin@example.com"),
			new Requester("Pauline Masson", "pauline.masson@example.com"),
			new Requester("Hélène Gauthier", "helene.gauthier@example.com"));

	private static final TicketPriority LOW = TicketPriority.LOW;

	private static final TicketPriority MEDIUM = TicketPriority.MEDIUM;

	private static final TicketPriority HIGH = TicketPriority.HIGH;

	private static final TicketPriority CRITICAL = TicketPriority.CRITICAL;

	// Indexes: categories 0-7 as above; technicians 0-9 as above; tags as in TAGS.
	private static final List<Template> TEMPLATES = List.of(
			new Template(1, new int[] { 1, 9 }, new int[] { 2, 3 }, List.of(HIGH, HIGH, MEDIUM, CRITICAL),
					List.of(new Variant("Connexion VPN impossible depuis le domicile",
							"Le client VPN affiche « délai d'attente dépassé » à chaque tentative depuis le domicile. "
									+ "La connexion internet fonctionne normalement."),
							new Variant("Le VPN se déconnecte toutes les dix minutes",
									"En télétravail, la connexion VPN tombe régulièrement et les fichiers ouverts "
											+ "sur le serveur sont perdus."),
							new Variant("Échec d'authentification au VPN",
									"Le VPN refuse l'identifiant habituel avec le message « certificat invalide ».")),
					List.of("Client VPN réinstallé dans la dernière version et profil de connexion réimporté.",
							"Certificat utilisateur expiré renouvelé ; la connexion est rétablie.",
							"Délai d'inactivité du concentrateur VPN ajusté pour le profil télétravail.",
							"Box de l'utilisateur redémarrée et port bloqué ouvert ; connexion stable.")),
			new Template(0, new int[] { 0, 9 }, new int[] { 1 }, List.of(MEDIUM, HIGH, LOW),
					List.of(new Variant("Wi-Fi instable en salle de réunion",
							"Les participants perdent la connexion Wi-Fi plusieurs fois par heure en salle Atlas."),
							new Variant("Pas de réseau sur le poste du bureau 214",
									"Le poste n'obtient plus d'adresse réseau ; le voyant de la prise reste éteint."),
							new Variant("Débit très lent au troisième étage",
									"Les transferts de fichiers et la visioconférence sont très lents depuis ce matin.")),
					List.of("Borne Wi-Fi défectueuse remplacée et canal réattribué.",
							"Câble réseau endommagé remplacé et port du commutateur réactivé.",
							"Boucle réseau supprimée sur le commutateur d'étage ; débit revenu à la normale.",
							"Bail DHCP libéré et pilote de la carte réseau mis à jour.")),
			new Template(2, new int[] { 2 }, new int[] { 4 }, List.of(HIGH, CRITICAL, CRITICAL),
					List.of(new Variant("Courriel suspect demandant les identifiants",
							"Un message imitant le service informatique demande de confirmer le mot de passe "
									+ "sur un lien externe."),
							new Variant("Clic sur un lien d'hameçonnage",
									"L'utilisateur a saisi ses identifiants sur une fausse page de connexion "
											+ "avant de se rendre compte de la fraude.")),
					List.of("Message signalé et supprimé de toutes les boîtes ; mot de passe réinitialisé par précaution.",
							"Sessions révoquées, mot de passe changé et double authentification vérifiée.",
							"Domaine frauduleux bloqué sur la passerelle de messagerie ; utilisateurs prévenus.")),
			new Template(2, new int[] { 2, 4 }, new int[] { 5, 8 }, List.of(HIGH, CRITICAL),
					List.of(new Variant("Alerte antivirus sur un poste de la comptabilité",
							"L'antivirus signale un fichier malveillant dans le dossier des téléchargements."),
							new Variant("Fenêtres publicitaires à répétition",
									"Des fenêtres publicitaires s'ouvrent dans le navigateur, même sans navigation.")),
					List.of("Poste isolé du réseau, analyse complète effectuée et fichier mis en quarantaine.",
							"Extension de navigateur malveillante supprimée et navigateur réinitialisé.",
							"Poste réinstallé à partir de l'image de référence après analyse.")),
			new Template(3, new int[] { 3, 8 }, new int[] { 6 }, List.of(LOW, LOW, MEDIUM),
					List.of(new Variant("Imprimante du deuxième étage en bourrage papier",
							"Bourrage papier répété sur l'imprimante partagée du deuxième étage."),
							new Variant("Impossible d'imprimer en couleur",
									"Les documents sortent uniquement en noir et blanc malgré l'option couleur."),
							new Variant("File d'impression bloquée",
									"Les travaux restent en attente dans la file et rien ne s'imprime.")),
					List.of("Rouleau d'entraînement nettoyé et papier remplacé par un grammage adapté.",
							"Cartouche cyan vide remplacée et pilote mis à jour.",
							"Service d'impression redémarré et travail corrompu supprimé de la file.")),
			new Template(3, new int[] { 3 }, new int[] { 7, 12 }, List.of(LOW, MEDIUM),
					List.of(new Variant("Le scanner n'envoie plus les documents par courriel",
							"La numérisation vers la messagerie échoue avec une erreur d'authentification SMTP.")),
					List.of("Mot de passe du compte de numérisation mis à jour sur le copieur.",
							"Adresse du serveur de messagerie corrigée dans la configuration du copieur.")),
			new Template(4, new int[] { 4, 8 }, new int[] { 8, 9 }, List.of(MEDIUM, HIGH, LOW),
					List.of(new Variant("Écran noir au démarrage du portable",
							"Le portable s'allume mais l'écran reste noir, aucun logo n'apparaît."),
							new Variant("Second écran non détecté",
									"Le deuxième écran de la station d'accueil n'est plus reconnu."),
							new Variant("Clavier du poste défectueux",
									"Plusieurs touches du clavier ne répondent plus.")),
					List.of("Barrette mémoire défectueuse remplacée.",
							"Micrologiciel de la station d'accueil mis à jour et câble changé.",
							"Clavier remplacé par un modèle neuf.",
							"Pilote graphique réinstallé et résolution réinitialisée.")),
			new Template(5, new int[] { 5 }, new int[] { 10, 11 }, List.of(MEDIUM, LOW, HIGH),
					List.of(new Variant("Licence de la suite bureautique expirée",
							"Les logiciels bureautiques passent en lecture seule et demandent une activation."),
							new Variant("Mise à jour de l'ERP en échec",
									"L'installation de la mise à jour de l'ERP s'arrête avec un code d'erreur."),
							new Variant("Application de paie qui se ferme à l'ouverture",
									"L'application de paie se ferme immédiatement après l'écran de démarrage.")),
					List.of("Licence réattribuée à l'utilisateur depuis la console d'administration.",
							"Mise à jour relancée avec les droits d'administration après libération d'espace disque.",
							"Cache de l'application vidé et dernière version réinstallée.")),
			new Template(6, new int[] { 6 }, new int[] { 12 }, List.of(MEDIUM, LOW, HIGH),
					List.of(new Variant("Outlook ne synchronise plus les messages",
							"Les nouveaux messages n'arrivent plus dans Outlook alors qu'ils sont visibles en ligne."),
							new Variant("Boîte aux lettres pleine",
									"Les messages entrants sont refusés : la boîte aux lettres a atteint son quota."),
							new Variant("Calendrier partagé inaccessible",
									"Le calendrier de l'équipe affiche « vous n'avez pas l'autorisation ».")),
					List.of("Profil Outlook recréé et fichier de cache reconstruit.",
							"Archivage en ligne activé et quota de la boîte augmenté.",
							"Droits de délégation du calendrier rétablis.")),
			new Template(7, new int[] { 7 }, new int[] { 13, 14 }, List.of(MEDIUM, HIGH, LOW),
					List.of(new Variant("Compte verrouillé après plusieurs tentatives",
							"Le compte est verrouillé après des saisies erronées du mot de passe."),
							new Variant("Mot de passe expiré en télétravail",
									"Le mot de passe a expiré et l'utilisateur ne peut pas le changer hors du réseau."),
							new Variant("Réinitialisation de la double authentification",
									"Le téléphone portant l'application d'authentification a été remplacé."),
							new Variant("Nouvel arrivant sans accès aux applications",
									"Le compte du nouveau collaborateur existe mais n'a accès à aucune application.")),
					List.of("Compte déverrouillé et mot de passe réinitialisé après vérification d'identité.",
							"Changement de mot de passe effectué via le portail en libre-service.",
							"Ancienne méthode de double authentification supprimée et nouvel appareil enregistré.",
							"Groupes d'accès attribués selon la fiche de poste.")));

}
