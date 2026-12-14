package net.attackstudioyt.pvptraining.client;

import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;

/** A small, lifecycle-aware client module; it never writes player input or sends combat actions. */
final class ClientModule {
	private final String id;
	private final String name;
	private final String description;
	private final ClientModuleCategory category;
	private final BooleanSupplier enabled;
	private final Consumer<Boolean> stateChange;
	private final KeyMapping keyMapping;

	ClientModule(String id, String name, String description, ClientModuleCategory category,
		BooleanSupplier enabled, Consumer<Boolean> stateChange, KeyMapping keyMapping) {
		this.id = Objects.requireNonNull(id);
		this.name = Objects.requireNonNull(name);
		this.description = Objects.requireNonNull(description);
		this.category = Objects.requireNonNull(category);
		this.enabled = Objects.requireNonNull(enabled);
		this.stateChange = Objects.requireNonNull(stateChange);
		this.keyMapping = Objects.requireNonNull(keyMapping);
	}

	String id() { return id; }
	String name() { return name; }
	String description() { return description; }
	ClientModuleCategory category() { return category; }
	boolean isEnabled() { return enabled.getAsBoolean(); }
	KeyMapping keyMapping() { return keyMapping; }

	void setEnabled(boolean value) {
		if (isEnabled() != value) stateChange.accept(value);
	}

	void toggle() {
		setEnabled(!isEnabled());
	}
}
