package starlightrescue;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The keyboard: binds every key (see Controls) to what it does on each screen, and lets the
 * player change the keys on the Controls screen.
 */
final class KeyboardInput {

    private final GamePanel game;

    private final Map<KeyStroke, List<Runnable>> keyHandlers = new HashMap<>();

    KeyboardInput(GamePanel game) {
        this.game = game;
    }

    /**
     * Connects a key (like "pressed UP") to a piece of code, replacing what the key did
     * before. The same key also works while SHIFT is held, so boosting never breaks the
     * other controls.
     */
    void bind(String keyStroke, Runnable action) {

        bindExact(keyStroke, action);

        if (!keyStroke.startsWith("shift ")) {
            bindExact("shift " + keyStroke, action);
        }
    }

    /** Connects exactly this key stroke to a piece of code, replacing what it did before. */
    void bindExact(String keyStroke, Runnable action) {

        KeyStroke stroke = KeyStroke.getKeyStroke(keyStroke);
        keyHandlers(stroke).clear();
        keyHandlers(stroke).add(action);
    }

    /** What a key stroke does: everything bound to it runs, in order. */
    private List<Runnable> keyHandlers(KeyStroke stroke) {

        List<Runnable> list = keyHandlers.get(stroke);

        if (list == null) {
            list = new ArrayList<>();
            keyHandlers.put(stroke, list);
            final List<Runnable> run = list;
            String name = stroke.toString();       // e.g. "pressed SPACE" or "shift pressed W"
            game.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(stroke, name);
            game.getActionMap().put(name, new AbstractAction() {

                @Override
                public void actionPerformed(ActionEvent e) {
                    // A key pressed while a transition still hides the new screen would act on a
                    // screen you cannot see yet, so it is ignored (letting go of a key always counts).
                    // Esc skips a cinematic (level 10, or fully upgraded); no other key does anything while one plays.
                    if (!stroke.isOnKeyRelease() && stroke.getKeyCode() == KeyEvent.VK_ESCAPE
                            && game.filmPlaying() && !game.transitions.covering()) {
                        game.skipFilm();
                        return;
                    }
                    if (!stroke.isOnKeyRelease() && (game.transitions.covering() || game.filmPlaying())) {
                        return;
                    }
                    for (Runnable r : new ArrayList<>(run)) {
                        r.run();
                    }
                }
            });
        }

        return list;
    }

    /** Adds what a key does when pressed (and, if given, released), with or without a modifier held. */
    private void bindKey(int code, Runnable press, Runnable release) {

        if (code == Controls.NONE) {
            return;
        }
        for (int mods : GamePanel.MODIFIERS) {
            if (press != null) {
                keyHandlers(KeyStroke.getKeyStroke(code, mods, false)).add(press);
            }
            if (release != null) {
                keyHandlers(KeyStroke.getKeyStroke(code, mods, true)).add(release);
            }
        }
    }

    /** Adds what an action's keys do (see Controls): both its key and its alternate. */
    private void bindAction(Controls.Action action, Runnable press, Runnable release) {

        for (int slot = 0; slot < Controls.SLOTS; slot++) {
            bindKey(game.controls.key(action, slot), press, release);
        }
    }

    /** Builds every key again, after the controls have changed. */
    void rebuildKeys() {

        game.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).clear();
        game.getActionMap().clear();
        keyHandlers.clear();

        // Let go of anything that was held, so nothing sticks
        if (game.player != null) {
            game.player.setMovingUp(false);
            game.player.setMovingDown(false);
            game.player.setMovingLeft(false);
            game.player.setMovingRight(false);
        }
        game.shooting = false;

        setupControls();
    }

    void setupControls() {

        setupMenuKeys();
        setupActionKeys();
    }

    /** The keys that always do the same thing: menus, confirming and going back, shortcuts. */
    private void setupMenuKeys() {

        // The arrow keys move around the menus (so do the movement keys, see setupActionKeys)
        int[][] arrows = {
            {KeyEvent.VK_UP, Controls.Action.UP.ordinal()},
            {KeyEvent.VK_DOWN, Controls.Action.DOWN.ordinal()},
            {KeyEvent.VK_LEFT, Controls.Action.LEFT.ordinal()},
            {KeyEvent.VK_RIGHT, Controls.Action.RIGHT.ordinal()}
        };
        for (int[] arrow : arrows) {
            Controls.Action direction = Controls.Action.values()[arrow[1]];
            if (game.controls.actionFor(arrow[0]) != direction) {
                final Runnable nav = () -> menuKey(direction);
                bindKey(arrow[0], nav, null);
            }
        }

        // SPACE skips the cut scenes, whatever the fire key is
        bind("pressed SPACE", () -> {
            if (game.currentState == GamePanel.GameState.TITLE_CARD) {
                game.skipTitleCard();
            } else if (game.currentState == GamePanel.GameState.OPENING) {
                game.startLaunch();
            } else if (game.currentState == GamePanel.GameState.WARP) {
                game.finishWarp();
            } else if (game.currentState == GamePanel.GameState.FINALE) {
                game.expeditionFlow.finishFinale();
            } else if (game.currentState == GamePanel.GameState.TAKEOFF) {
                game.expeditionFlow.finishTakeoff();
            }
        });

        // ENTER = confirm / continue,  ESC = back / pause / skip
        bind("pressed ENTER", game.navigation::handleConfirm);
        bind("pressed ESCAPE", game.navigation::handleEscape);

        // I = how to play,  H = hangar (from the main menu)
        bind("pressed I", () -> {
            if (game.currentState == GamePanel.GameState.MENU) {
                game.helpPage = 0;
                game.currentState = GamePanel.GameState.INSTRUCTIONS;
            }
        });

        bind("pressed H", () -> {
            if (game.currentState == GamePanel.GameState.MENU) {
                game.sound.play(SoundManager.Sfx.CLICK);
                game.station.openHangarFromMenu();
            }
        });

        // Q = quests, from the menu or the pause screen
        bind("pressed Q", () -> {
            if (game.currentState == GamePanel.GameState.MENU || game.currentState == GamePanel.GameState.PAUSED) {
                game.sound.play(SoundManager.Sfx.CLICK);
                game.progression.openProgress(game.currentState);
            }
        });

        // R = retry (game over), repair (hangar)
        bind("pressed R", () -> {
            if (game.currentState == GamePanel.GameState.GAME_OVER) {
                if (game.battle.gameOverReady()) {
                    game.retry();
                } else {
                    game.battle.skipGameOverAnimation();
                }
            } else if (game.currentState == GamePanel.GameState.UPGRADE && !game.hangarFromMenu) {
                game.station.repairAllParts();
            }
        });

        // M = back to the main menu
        bind("pressed M", () -> {
            if (game.currentState == GamePanel.GameState.GAME_OVER
                || game.currentState == GamePanel.GameState.MISSION_COMPLETE
                || game.currentState == GamePanel.GameState.PAUSED
                || game.currentState == GamePanel.GameState.VICTORY
                || game.currentState == GamePanel.GameState.RADAR) {
                game.returnToMenu();
            }
        });

        // Z, BACKSPACE or CTRL+Z = undo in the hangar
        Runnable undo = () -> {
            if (game.currentState == GamePanel.GameState.UPGRADE) {
                game.station.undoHangar();
            }
        };
        bind("pressed Z", undo);
        bind("pressed BACK_SPACE", undo);
        bindExact("ctrl pressed Z", undo);

        // 1 - 6: buy an upgrade (hangar), use the quick shop (playing: 1 - 5, 5 hires an ally), or pick a help page
        for (int i = 0; i < Upgrades.TRACKS; i++) {

            final int slot = i;

            bind("pressed " + (i + 1), () -> {
                if (game.currentState == GamePanel.GameState.UPGRADE) {
                    game.station.buyUpgrade(slot);
                } else if (game.currentState == GamePanel.GameState.PLAYING && slot < Layout.QUICK_SLOTS.length) {
                    game.quickShop.quickBuy(slot);
                } else if (game.currentState == GamePanel.GameState.OUTFIT && slot < Blaster.TRACKS) {
                    game.expeditionFlow.buyBlaster(slot);
                } else if (game.currentState == GamePanel.GameState.RADAR && slot < Expedition.CHOICES) {
                    game.expeditionFlow.selectRadarPlanet(slot);
                } else if (game.currentState == GamePanel.GameState.INSTRUCTIONS && slot < Layout.HELP_TABS.length) {
                    game.helpPage = slot;
                } else if (game.currentState == GamePanel.GameState.PAINT_SHOP && slot < Paint.Slot.values().length) {
                    game.paintShop.showSlot(Paint.Slot.values()[slot]);
                }
            });

            // SHIFT + 1 - 6 sells an upgrade in the hangar (bound after the line above on purpose)
            bindExact("shift pressed " + (i + 1), () -> {
                if (game.currentState == GamePanel.GameState.UPGRADE) {
                    game.station.sellUpgrade(slot);
                } else if (game.currentState == GamePanel.GameState.PLAYING && slot < Layout.QUICK_SLOTS.length) {
                    game.quickShop.quickBuy(slot);
                }
            });
        }

        // 7 buys the AUTOPILOT in the hangar, SHIFT + 7 sells it
        bind("pressed 7", () -> {
            if (game.currentState == GamePanel.GameState.UPGRADE) {
                game.station.buyAutopilot();
            }
        });
        bindExact("shift pressed 7", () -> {
            if (game.currentState == GamePanel.GameState.UPGRADE) {
                game.station.sellAutopilot();
            }
        });
    }

    /** A direction key in the menus: pages, ships, the spawn amount, the radar's planets. */
    private void menuKey(Controls.Action direction) {

        switch (direction) {

            case UP:
                if (game.currentState == GamePanel.GameState.RADAR) {
                    game.expeditionFlow.selectRadarPlanet(game.expedition.selected - 1);
                } else if (game.currentState == GamePanel.GameState.PAINT_SHOP) {
                    game.paintShop.moveCursor(0, -1);
                }
                break;

            case DOWN:
                if (game.currentState == GamePanel.GameState.RADAR) {
                    game.expeditionFlow.selectRadarPlanet(game.expedition.selected + 1);
                } else if (game.currentState == GamePanel.GameState.PAINT_SHOP) {
                    game.paintShop.moveCursor(0, 1);
                }
                break;

            case LEFT:
                if (game.currentState == GamePanel.GameState.INSTRUCTIONS) {
                    game.helpPage = Math.max(0, game.helpPage - 1);
                } else if (game.currentState == GamePanel.GameState.PAINT_SHOP) {
                    game.paintShop.moveCursor(-1, 0);
                } else if (game.currentState == GamePanel.GameState.PROGRESS) {
                    game.progression.stepProgressShip(-1);
                } else if (game.currentState == GamePanel.GameState.MENU) {
                    game.station.cycleLobbyShip(-1);                     // the arrow keys pick the lobby's ship
                    game.sound.play(SoundManager.Sfx.CLICK);
                } else if (game.currentState == GamePanel.GameState.SETTINGS && game.spawnRate.ordinal() > 0) {
                    game.spawnRate = game.spawnRate.previous();      // the arrow keys change the spawn amount (stopping at FEW)
                    game.saves.saveProgress();
                    game.sound.play(SoundManager.Sfx.CLICK);
                }
                break;

            case RIGHT:
                if (game.currentState == GamePanel.GameState.INSTRUCTIONS) {
                    game.helpPage = Math.min(Layout.HELP_TABS.length - 1, game.helpPage + 1);
                } else if (game.currentState == GamePanel.GameState.PAINT_SHOP) {
                    game.paintShop.moveCursor(1, 0);
                } else if (game.currentState == GamePanel.GameState.PROGRESS) {
                    game.progression.stepProgressShip(1);
                } else if (game.currentState == GamePanel.GameState.MENU) {
                    game.station.cycleLobbyShip(1);
                    game.sound.play(SoundManager.Sfx.CLICK);
                } else if (game.currentState == GamePanel.GameState.SETTINGS && game.spawnRate.ordinal() < GamePanel.SpawnRate.values().length - 1) {
                    game.spawnRate = game.spawnRate.next();          // (stopping at MANY)
                    game.saves.saveProgress();
                    game.sound.play(SoundManager.Sfx.CLICK);
                }
                break;

            default:
                break;
        }
    }

    /** The changeable keys (see Controls): moving, shooting, boosting and the rest. */
    private void setupActionKeys() {

        // MOVE. On a planet, up jumps and down drops through a ledge. In the menus they move around.
        bindAction(Controls.Action.UP,
            () -> {
                if (game.currentState == GamePanel.GameState.PLAYING) {
                    game.autopilot.playerSteered();         // (a movement key takes over from the autopilot for a moment)
                    game.player.setMovingUp(true);
                } else if (game.currentState == GamePanel.GameState.PLANET) {
                    game.planetLevel.explorer.pressJump();
                } else {
                    menuKey(Controls.Action.UP);
                }
            },
            () -> {
                game.player.setMovingUp(false);
                if (game.planetLevel != null) {
                    game.planetLevel.explorer.releaseJump();
                }
            });

        bindAction(Controls.Action.DOWN,
            () -> {
                if (game.currentState == GamePanel.GameState.PLAYING) {
                    game.autopilot.playerSteered();         // (a movement key takes over from the autopilot for a moment)
                    game.player.setMovingDown(true);
                } else if (game.currentState == GamePanel.GameState.PLANET) {
                    game.planetLevel.explorer.dropKey = true;
                } else {
                    menuKey(Controls.Action.DOWN);
                }
            },
            () -> {
                game.player.setMovingDown(false);
                if (game.planetLevel != null) {
                    game.planetLevel.explorer.dropKey = false;
                }
            });

        bindAction(Controls.Action.LEFT,
            () -> {
                if (game.currentState == GamePanel.GameState.PLAYING) {
                    game.autopilot.playerSteered();         // (a movement key takes over from the autopilot for a moment)
                    game.player.setMovingLeft(true);
                } else if (game.currentState == GamePanel.GameState.PLANET) {
                    game.planetLevel.explorer.left = true;
                } else {
                    menuKey(Controls.Action.LEFT);
                }
            },
            () -> {
                game.player.setMovingLeft(false);
                if (game.planetLevel != null) {
                    game.planetLevel.explorer.left = false;
                }
            });

        bindAction(Controls.Action.RIGHT,
            () -> {
                if (game.currentState == GamePanel.GameState.PLAYING) {
                    game.autopilot.playerSteered();         // (a movement key takes over from the autopilot for a moment)
                    game.player.setMovingRight(true);
                } else if (game.currentState == GamePanel.GameState.PLANET) {
                    game.planetLevel.explorer.right = true;
                } else {
                    menuKey(Controls.Action.RIGHT);
                }
            },
            () -> {
                game.player.setMovingRight(false);
                if (game.planetLevel != null) {
                    game.planetLevel.explorer.right = false;
                }
            });

        // SHOOT (hold)
        bindAction(Controls.Action.FIRE,
            () -> {
                if (game.currentState == GamePanel.GameState.PLAYING) {
                    game.shooting = true;
                } else if (game.currentState == GamePanel.GameState.PLANET) {
                    if (game.planetLevel.briefing) {
                        game.planetLevel.closeBriefing();               // the first press closes the controls card
                        return;
                    }
                    game.planetLevel.explorer.aiming = false;        // without the mouse the blaster auto-aims
                    game.planetLevel.explorer.fire = true;
                }
            },
            () -> {
                game.shooting = false;
                if (game.planetLevel != null) {
                    game.planetLevel.explorer.fire = false;
                }
            });

        // BOOST (needs ENGINES MK II). On foot: a dash nothing can hurt.
        bindAction(Controls.Action.BOOST, () -> {
            if (game.currentState == GamePanel.GameState.PLANET) {
                game.planetLevel.explorer.pressDash();
            } else {
                game.weapons.tryBoost();
            }
        }, null);

        // RELOAD early
        bindAction(Controls.Action.RELOAD, () -> {
            if (game.currentState == GamePanel.GameState.PLAYING && !game.weapons.dropLaser()) {
                game.weapons.startManualReload();               // (while the laser lasts, reload puts it away instead)
            }
        }, null);

        // SWITCH the max weapon (once CANNONS is fully upgraded), in battle or in the hangar
        bindAction(Controls.Action.SWITCH_WEAPON, () -> {
            if (game.weapons.dropLaser()) {
                return;                                         // while the laser lasts, the switch key puts it away
            }
            if (game.currentState == GamePanel.GameState.PLAYING || game.currentState == GamePanel.GameState.UPGRADE) {
                game.weapons.cycleMaxWeapon();
            }
        }, null);

        // The full-power abilities (only once every upgrade track is maxed)
        bindAction(Controls.Action.NOVA, () -> {
            if (game.currentState == GamePanel.GameState.PLAYING) {
                game.weapons.useNova();
            }
        }, null);

        bindAction(Controls.Action.OVERDRIVE, () -> {
            if (game.currentState == GamePanel.GameState.PLAYING) {
                game.weapons.useOverdrive();
            }
        }, null);

        bindAction(Controls.Action.PAUSE, game.navigation::togglePause, null);

        // AUTOPILOT on / off (once it is fitted in the hangar)
        bindAction(Controls.Action.AUTOPILOT, () -> {
            if (game.currentState == GamePanel.GameState.PLAYING) {
                game.autopilot.toggle();
            }
        }, null);

        // MUTE / unmute everything
        bindAction(Controls.Action.MUTE, () -> {
            game.sound.toggleAll();
            game.saves.saveProgress();
        }, null);
    }

    /** Starts waiting for a key for an action's slot (0 = key, 1 = alternate). */
    void startRebind(Controls.Action action, int slot) {
        game.rebindAction = action;
        game.rebindSlot = slot;
        game.controlsMessage = "Press a key for " + action.label + "   (Esc cancels, Backspace clears)";
        game.controlsMessageGood = true;
        game.sound.play(SoundManager.Sfx.CLICK);
    }

    /** A key pressed while the Controls screen is waiting for one. */
    void captureKey(int code) {

        if (game.rebindAction == null) {
            return;
        }

        Controls.Action action = game.rebindAction;
        game.rebindAction = null;

        if (code == KeyEvent.VK_ESCAPE) {
            game.controlsMessage = "Nothing changed";
            game.controlsMessageGood = true;
            return;
        }

        String before = game.controls.keysText(action);
        String result = (code == KeyEvent.VK_BACK_SPACE || code == KeyEvent.VK_DELETE)
            ? game.controls.clear(action, game.rebindSlot)
            : game.controls.set(action, game.rebindSlot, code);
        boolean changed = !before.equals(game.controls.keysText(action));

        game.controlsMessage = (result == null) ? "Nothing changed" : result;
        game.controlsMessageGood = changed;
        game.sound.play(changed ? SoundManager.Sfx.UPGRADE : SoundManager.Sfx.EMPTY);

        if (changed) {
            rebuildKeys();
            game.saves.saveProgress();
        }
    }

    void resetControls() {
        game.controls.reset();
        game.rebindAction = null;
        rebuildKeys();
        game.saves.saveProgress();
        game.controlsMessage = "Every key is back to how it came";
        game.controlsMessageGood = true;
        game.sound.play(SoundManager.Sfx.UNDO);
    }

    void openControls() {
        game.rebindAction = null;
        game.controlsMessage = null;
        game.currentState = GamePanel.GameState.CONTROLS;
    }

    /** While the Controls screen waits for a key, it takes the key before anything else sees it. */
    void listenForRebinds() {

        if (GraphicsEnvironment.isHeadless()) {
            return;
        }
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e -> {
            if (game.rebindAction == null || game.currentState != GamePanel.GameState.CONTROLS) {
                return false;
            }
            if (e.getID() == KeyEvent.KEY_PRESSED) {
                captureKey(e.getKeyCode());
            }
            return true;            // used up: the key does nothing else while being picked
        });
    }
}
