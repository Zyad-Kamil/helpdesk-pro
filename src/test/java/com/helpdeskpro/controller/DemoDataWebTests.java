package com.helpdeskpro.controller;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The screens rendered on a copy of the versioned demo database. Read-only requests only. */
@SpringBootTest
@AutoConfigureMockMvc
class DemoDataWebTests {

	@Autowired
	private MockMvc mockMvc;

	@DynamicPropertySource
	static void useACopyOfTheDemoDatabase(DynamicPropertyRegistry registry) {
		Path copy = Path.of("target", "demo-web-tests", "helpdesk");
		try {
			Files.createDirectories(copy.getParent());
			Files.copy(Path.of("data", "demo", "helpdesk.mv.db"), Path.of(copy + ".mv.db"),
					StandardCopyOption.REPLACE_EXISTING);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		registry.add("spring.datasource.url",
				() -> "jdbc:h2:file:" + copy.toAbsolutePath().toString().replace('\\', '/') + ";IFEXISTS=TRUE");
		registry.add("spring.jpa.hibernate.ddl-auto", () -> "update");
	}

	@Test
	void dashboardShowsTheDemoFigures() throws Exception {
		this.mockMvc.perform(get("/"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("id=\"stat-total\">80</strong>")))
			.andExpect(content().string(matchesPattern("(?s).*id=\"stat-open\">22</span>.*")))
			.andExpect(content().string(matchesPattern("(?s).*id=\"stat-in-progress\">16</span>.*")))
			.andExpect(content().string(matchesPattern("(?s).*id=\"stat-resolved\">18</span>.*")))
			.andExpect(content().string(matchesPattern("(?s).*id=\"stat-closed\">24</span>.*")))
			.andExpect(content().string(matchesPattern("(?s).*id=\"stat-technicians\">8</span>.*")))
			.andExpect(content().string(containsString("id=\"stat-ontime\"")))
			.andExpect(content().string(containsString("hp-donut-seg")));
	}

	@Test
	void ticketListBoardAndDetailRender() throws Exception {
		this.mockMvc.perform(get("/tickets"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("<span>80</span> ticket(s)")));
		this.mockMvc.perform(get("/tickets").param("keyword", "VPN"))
			.andExpect(content().string(containsString("Connexion VPN")));
		this.mockMvc.perform(get("/tickets/board"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("class=\"hp-col-count\">22<")))
			.andExpect(content().string(containsString("class=\"hp-col-count\">24<")));
		for (int id : new int[] { 1, 40, 80 }) {
			this.mockMvc.perform(get("/tickets/" + id))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Cycle de vie du ticket")));
		}
	}

	@Test
	void referenceScreensRender() throws Exception {
		this.mockMvc.perform(get("/technicians"))
			.andExpect(content().string(containsString("<span>10</span> technicien(s)")))
			.andExpect(content().string(containsString("Inactif")));
		this.mockMvc.perform(get("/profiles")).andExpect(content().string(containsString("<span>10</span> profil(s)")));
		this.mockMvc.perform(get("/categories"))
			.andExpect(content().string(containsString("<span>8</span> catégorie(s)")));
		this.mockMvc.perform(get("/tags")).andExpect(content().string(containsString("<span>15</span> tag(s)")));
	}

}
