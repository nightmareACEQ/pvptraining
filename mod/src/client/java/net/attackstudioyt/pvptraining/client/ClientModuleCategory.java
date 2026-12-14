package net.attackstudioyt.pvptraining.client;

/** The five compact ClickGUI columns from the visual reference. */
enum ClientModuleCategory {
	COMBAT("Combat"),
	MOVEMENT("Movement"),
	RENDER("Render"),
	PLAYER("Player"),
	MISC("Misc");

	final String title;

	ClientModuleCategory(String title) {
		this.title = title;
	}
}
