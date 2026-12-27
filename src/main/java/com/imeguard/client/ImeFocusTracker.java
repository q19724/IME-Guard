package com.imeguard.client;

import com.imeguard.ImeGuardMod;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.font.TextFieldHelper;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.client.gui.screens.inventory.HangingSignEditScreen;
import net.minecraft.client.gui.screens.inventory.SignEditScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Recognises vanilla text input without needing mixins.
 *
 * <p>Most vanilla fields are EditBox instances. Chat and generic fields expose
 * their focus through Screen#getFocused(), while BookEditScreen temporarily
 * clears focus every frame and signs handle typed characters directly, so those
 * screens are recognised by type. A few vanilla screens focus an EditBox
 * directly instead of making it the screen's focused child (for example the
 * creative search tab and the recipe book search box), so children are also
 * checked for a focused text field. Private cursor fields are read
 * reflectively only to position the candidate panel; failure falls back to a
 * sensible fixed anchor and never affects input itself.</p>
 */
public final class ImeFocusTracker {
    private static final Map<String, Field> FIELD_CACHE = new ConcurrentHashMap<>();

    private ImeFocusTracker() {
    }

    public static Optional<TextTarget> findTarget(Minecraft minecraft) {
        Screen screen = minecraft.screen;
        if (screen == null || !minecraft.isWindowActive() || minecraft.getOverlay() != null) {
            return Optional.empty();
        }

        if (screen instanceof BookEditScreen bookEditScreen) {
            return Optional.of(bookTarget(minecraft, bookEditScreen));
        }
        if (screen instanceof AbstractSignEditScreen signEditScreen) {
            return Optional.of(signTarget(minecraft, signEditScreen));
        }

        GuiEventListener focused = deepFocused(screen);
        if (focused instanceof EditBox editBox) {
            return editBoxTarget(editBox);
        }
        if (focused instanceof MultiLineEditBox multiLine) {
            return multiLineTarget(multiLine);
        }

        // CreativeModeInventoryScreen and RecipeBookComponent call
        // setFocused(true) on their private EditBox without registering it as
        // the screen's focused child. Search visible descendants as a fallback.
        return findIndirectTextTarget(screen, 0);
    }

    private static Optional<TextTarget> editBoxTarget(EditBox editBox) {
        if (!editBox.canConsumeInput() || !editBox.isVisible()) {
            return Optional.empty();
        }
        int x = Mth.clamp(editBox.getScreenX(editBox.getCursorPosition()),
                editBox.getX(), editBox.getX() + editBox.getWidth());
        int y = editBox.getY();
        if (editBox.isBordered()) {
            y += Math.max(0, (editBox.getHeight() - 8) / 2);
        }
        return Optional.of(new TextTarget(x, y, TextTarget.Kind.EDIT_BOX));
    }

    private static Optional<TextTarget> multiLineTarget(MultiLineEditBox multiLine) {
        if (!multiLine.isFocused() || !multiLine.visible) {
            return Optional.empty();
        }
        return Optional.of(new TextTarget(multiLine.getX() + 8, multiLine.getY() + 8, TextTarget.Kind.MULTILINE));
    }

    private static Optional<TextTarget> findIndirectTextTarget(ContainerEventHandler container, int depth) {
        if (depth > 4) {
            return Optional.empty();
        }
        for (GuiEventListener child : container.children()) {
            if (child instanceof EditBox editBox) {
                if (editBox.isFocused()) {
                    Optional<TextTarget> target = editBoxTarget(editBox);
                    if (target.isPresent()) {
                        return target;
                    }
                }
            } else if (child instanceof MultiLineEditBox multiLine) {
                if (multiLine.isFocused()) {
                    Optional<TextTarget> target = multiLineTarget(multiLine);
                    if (target.isPresent()) {
                        return target;
                    }
                }
            } else if (child instanceof RecipeBookComponent recipeBook) {
                if (recipeBook.isVisible()) {
                    Object searchBox = readField(RecipeBookComponent.class, "searchBox", recipeBook);
                    if (searchBox instanceof EditBox editBox && editBox.isFocused()) {
                        Optional<TextTarget> target = editBoxTarget(editBox);
                        if (target.isPresent()) {
                            return target;
                        }
                    }
                }
            } else if (child instanceof ContainerEventHandler nested) {
                Optional<TextTarget> target = findIndirectTextTarget(nested, depth + 1);
                if (target.isPresent()) {
                    return target;
                }
            }
        }
        return Optional.empty();
    }

    private static GuiEventListener deepFocused(Screen screen) {
        GuiEventListener focused = screen.getFocused();
        while (focused instanceof ContainerEventHandler container) {
            GuiEventListener next = container.getFocused();
            if (next == null || next == focused) {
                break;
            }
            focused = next;
        }
        return focused;
    }

    private static TextTarget bookTarget(Minecraft minecraft, BookEditScreen screen) {
        if (readBoolean(BookEditScreen.class, "isSigning", screen, false)) {
            String title = readString(BookEditScreen.class, "title", screen, "");
            int cursor = title.length();
            Object helper = readField(BookEditScreen.class, "titleEdit", screen);
            if (helper instanceof TextFieldHelper textFieldHelper) {
                cursor = textFieldHelper.getCursorPos();
            }
            cursor = Mth.clamp(cursor, 0, title.length());

            Font font = minecraft.font;
            int textWidth = font.width(title);
            int startX = (screen.width - 192) / 2 + 36 + (114 - textWidth) / 2;
            int cursorX = startX + font.width(title.substring(0, cursor));
            return new TextTarget(cursorX, 50, TextTarget.Kind.BOOK_TITLE);
        }

        Object displayCache = readField(BookEditScreen.class, "displayCache", screen);
        if (displayCache != null) {
            Object cursor = readField(displayCache.getClass(), "cursor", displayCache);
            if (cursor != null) {
                int localX = readInt(cursor.getClass(), "x", cursor, 0);
                int localY = readInt(cursor.getClass(), "y", cursor, 0);
                int x = localX + (screen.width - 192) / 2 + 36;
                int y = localY + 32;
                return new TextTarget(x, y, TextTarget.Kind.BOOK_PAGE);
            }
        }
        return new TextTarget(screen.width / 2, (screen.height - 192) / 2 + 32, TextTarget.Kind.BOOK_PAGE);
    }

    private static TextTarget signTarget(Minecraft minecraft, AbstractSignEditScreen screen) {
        int line = Mth.clamp(readInt(AbstractSignEditScreen.class, "line", screen, 0), 0, 3);
        String[] messages = readStringArray(AbstractSignEditScreen.class, "messages", screen);
        String lineText = messages != null && line < messages.length && messages[line] != null ? messages[line] : "";

        int cursor = lineText.length();
        Object signField = readField(AbstractSignEditScreen.class, "signField", screen);
        if (signField instanceof TextFieldHelper helper) {
            cursor = helper.getCursorPos();
        }
        cursor = Mth.clamp(cursor, 0, lineText.length());

        Object signObject = readField(AbstractSignEditScreen.class, "sign", screen);
        SignBlockEntity sign = signObject instanceof SignBlockEntity blockEntity ? blockEntity : null;
        int lineHeight = sign != null ? sign.getTextLineHeight() : 10;

        float originY = screen instanceof HangingSignEditScreen ? 125.0F : 90.0F;
        if (sign != null) {
            BlockState state = sign.getBlockState();
            if (screen instanceof SignEditScreen && !(state.getBlock() instanceof StandingSignBlock)) {
                // Wall signs use the standing-sign screen, whose offset adds 35 px.
                originY += 35.0F;
            }
        }
        float textScale = screen instanceof SignEditScreen ? 0.9765628F : 1.0F;
        Font font = minecraft.font;
        int textWidth = font.width(lineText);
        int prefixWidth = font.width(lineText.substring(0, cursor));
        float x = screen.width / 2.0F + (prefixWidth - textWidth / 2.0F) * textScale;
        // Place the panel below the whole sign block instead of over the next
        // sign lines. The renderer adds its usual caret gap below this anchor.
        float cursorY = originY + (line * lineHeight - 2.0F * lineHeight) * textScale;
        float blockBottom = originY + 2.0F * lineHeight * textScale;
        return new TextTarget(Math.round(x), Math.round(blockBottom),
                Math.round(x), Math.round(cursorY), TextTarget.Kind.SIGN);
    }

    private static Object readField(Class<?> owner, String name, Object instance) {
        Field field = findField(owner, name);
        if (field == null) {
            return null;
        }
        try {
            return field.get(instance);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            ImeGuardMod.LOGGER.debug("Could not read {}.{} for candidate anchoring", owner.getSimpleName(), name, exception);
            return null;
        }
    }

    private static boolean readBoolean(Class<?> owner, String name, Object instance, boolean fallback) {
        Object value = readField(owner, name, instance);
        return value instanceof Boolean bool ? bool : fallback;
    }

    private static int readInt(Class<?> owner, String name, Object instance, int fallback) {
        Object value = readField(owner, name, instance);
        return value instanceof Number number ? number.intValue() : fallback;
    }

    private static String readString(Class<?> owner, String name, Object instance, String fallback) {
        Object value = readField(owner, name, instance);
        return value instanceof String string ? string : fallback;
    }

    private static String[] readStringArray(Class<?> owner, String name, Object instance) {
        Object value = readField(owner, name, instance);
        return value instanceof String[] strings ? strings : null;
    }

    private static Field findField(Class<?> owner, String name) {
        String key = owner.getName() + "#" + name;
        Field cached = FIELD_CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        for (Class<?> current = owner; current != null; current = current.getSuperclass()) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                FIELD_CACHE.put(key, field);
                return field;
            } catch (NoSuchFieldException ignored) {
                // Walk up to the superclass.
            } catch (RuntimeException exception) {
                ImeGuardMod.LOGGER.debug("Could not access field {} on {}", name, current.getName(), exception);
                return null;
            }
        }
        return null;
    }
}
