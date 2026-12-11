package starlightrescue;

/** The hyperspace jump plays once around picking a planet; the planet's banner does not come back after the card. */
public class PopOnceTest {
    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        GamePanel.GameState M = GamePanel.GameState.MENU, R = GamePanel.GameState.RADAR, U = GamePanel.GameState.UPGRADE,
                            T = GamePanel.GameState.TITLE_CARD, MS = GamePanel.GameState.MODE_SELECT;
        Shots.check(Transition.forChange(MS, R) instanceof Transition.Pixelate, "into the radar from the menus: no jump yet");
        Shots.check(Transition.forChange(U, R) instanceof Transition.Pixelate, "into the radar from the station: no jump yet");
        Shots.check(Transition.forChange(R, T) instanceof Transition.HyperJump, "launching from the radar: the one jump");
        Shots.check(Transition.forChange(MS, T) instanceof Transition.HyperJump, "other modes still jump into their first battle");

        GamePanel s = Shots.battle(GamePanel.GameMode.EXPEDITION, GamePanel.Difficulty.MODERATE);
        s.expeditionFlow.openRadar();
        s.expedition.current = s.expedition.choices[0];
        s.expeditionFlow.landOnPlanet();
        for (int i = 0; i < 2000 && !s.planetLevel.briefing; i++) s.step();
        Shots.check(s.planetLevel.briefing && s.planetLevel.bannerTimer == 0, "the planet's banner is gone when the controls card opens");
        for (int i = 0; i < 20; i++) s.step();
        s.planetLevel.closeBriefing();
        s.step();
        Shots.check(s.planetLevel.bannerTimer == 0, "and it does not come back after the card closes");
        System.out.println("fails " + Shots.fails);
        System.exit(Shots.fails == 0 ? 0 : 1);
    }
}
