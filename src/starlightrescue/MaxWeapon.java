package starlightrescue;

/**
 * The three max weapons. Once CANNONS is fully upgraded, the player picks one of
 * these, and can switch at any time (C in battle, or SWITCH on the Cannons card
 * in the hangar). The choice is saved with each mode's ship.
 *
 *   TEMPEST CHAIN   lightning that strikes the nearest target ahead, then leaps
 *                   to three more, a good deal weaker each leap (no aiming needed)
 *   NOVA SWARM      five golden stars a volley, each hunting its own alien, which
 *                   split in two when they hit
 *   STARFALL LANCE  hold fire to charge, let go for a beam across the screen that
 *                   pierces everything (quick taps fire small shots)
 */
enum MaxWeapon {

    TEMPEST_CHAIN("Tempest Chain", "chain lightning", "Lightning strikes the nearest alien ahead, then leaps to three more"),
    NOVA_SWARM("Nova Swarm", "hunting stars", "Five stars each hunt their own alien, and split in two when they hit"),
    STARFALL_LANCE("Starfall Lance", "charge beam", "Hold fire to charge, let go: a beam that pierces everything");

    final String title;
    final String tag;       // a few words, for the Cannons card
    final String blurb;     // a full line, for the message when you switch

    MaxWeapon(String title, String tag, String blurb) {
        this.title = title;
        this.tag = tag;
        this.blurb = blurb;
    }

    /** The next one in turn (after the last comes the first again). */
    MaxWeapon next() {
        MaxWeapon[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    /** Reads a saved choice back; anything unknown (like the old Omega Cannon) gives the Tempest Chain. */
    static MaxWeapon parse(String text) {

        if (text != null) {
            for (MaxWeapon weapon : values()) {
                if (weapon.name().equalsIgnoreCase(text.trim())) {
                    return weapon;
                }
            }
        }

        return TEMPEST_CHAIN;
    }
}
