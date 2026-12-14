package net.attackstudioyt.pvptraining.client;

/** Stable UI groups for independent, client-only diagnostic and training modules. */
enum ClientModuleCategory {
	COMBAT("Combat"),
	MOVEMENT("Movement"),
	WEAPONS("Weapons"),
	TRAINING("Training"),
	VISUALS("Visuals"),
	PLAYER("Player"),
	UTILITY("Utility"),
	SETTINGS("Settings");

	final String title;

	ClientModuleCategory(String title) {
		this.title = title;
	}
}
