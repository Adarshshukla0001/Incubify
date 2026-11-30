package com.its.backend.enums;

/** Extra electrical load per person on top of a laptop and charger (watts). */
public enum EquipmentLoad {
    NONE("Only laptops", 0),
    LIGHT("Extra monitors, printers, small devices", 100),
    HEAVY("Power-hungry equipment (3D printers, GPUs, machines)", 400);

    private final String label;
    private final int extraWattsPerPerson;

    EquipmentLoad(String label, int extraWattsPerPerson) {
        this.label = label;
        this.extraWattsPerPerson = extraWattsPerPerson;
    }

    public String getLabel() {
        return label;
    }

    public int getExtraWattsPerPerson() {
        return extraWattsPerPerson;
    }
}
