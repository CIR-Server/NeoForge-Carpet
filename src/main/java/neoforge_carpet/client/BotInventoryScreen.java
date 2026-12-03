package neoforge_carpet.client;

import neoforge_carpet.player.BotInventoryAction;
import neoforge_carpet.player.BotInventoryPage;
import neoforge_carpet.player.BotInventoryUi;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import static neoforge_carpet.player.BotInventoryAction.*;
import static neoforge_carpet.player.BotInventoryPage.*;

public class BotInventoryScreen extends ContainerScreen {
    private static final ResourceLocation CONTAINER_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final int STORAGE_WIDTH = 176;
    private static final int ACTION_WIDTH = 234;
    private static final int TAB_WIDTH = 68;
    private static final int MODE_X = 68;
    private static final int INPUT_X = 144;
    private static final int APPLY_X = 197;
    private static final int HELP_Y = 18;
    private static final int ACTION_ROWS = 8;
    private static final int ROW_HEIGHT = 19;
    private static final int ACTION_BACKGROUND = 0xff202020;
    private static final int VANILLA_TEXT = 0xff404040;
    private static final int ACCENT = 0xff83d9bb;
    private static final int TEXT = 0xffe3eaf0;
    private static final int ERROR = 0xfff4a394;
    private final BotInventoryPage page;
    private final int curioPage;
    private final int curioPages;
    private final List<String> curios;
    private final Button[] runButtons = new Button[ACTION_ROWS];
    private final String[] previousInput = new String[ACTION_ROWS];
    private List<FormattedCharSequence> actionHelp = List.of();
    private CycleButton<String> interaction;
    private Component inputError = Component.empty();

    public BotInventoryScreen(ChestMenu menu, Inventory inventory, Component title, BotInventoryPage page,
                              int curioPage, int curioPages, List<String> curios) {
        super(menu, inventory, title);
        this.page = page;
        this.curioPage = curioPage;
        this.curioPages = curioPages;
        this.curios = List.copyOf(curios);
        imageWidth = panelX() + TAB_WIDTH + 8;
        if (page == EQUIPMENT) {
            int trim = (EQUIPMENT.rows() - BAG.rows()) * 18;
            imageHeight -= trim;
            inventoryLabelY -= trim;
        }
    }

    @Override
    protected void init() {
        if (page == ACTIONS) {
            actionHelp = font.split(BotInventoryUi.text("actions_help"), ACTION_WIDTH - 16);
            imageHeight = rowY(ACTION_ROWS) + 11;
        }
        super.init();
        pageButton(15, BotInventoryUi.text("bag"), BAG);
        pageButton(37, BotInventoryUi.text("gear"), EQUIPMENT);
        pageButton(59, BotInventoryUi.text("actions"), ACTIONS);
        switch (page) {
            case BAG -> { }
            case EQUIPMENT -> addCurioPageButtons();
            case ACTIONS -> addActionButtons();
        }
    }

    private void pageButton(int y, Component title, BotInventoryPage target) {
        Button button = button(panelX(), y, TAB_WIDTH, 17, title, target.ordinal());
        button.active = page != target;
    }

    private void addCurioPageButtons() {
        if (curioPages > 1) {
            button(panelX(), 104, 19, 15, Component.literal("<"), PREVIOUS_CURIOS).active = curioPage > 0;
            button(panelX() + TAB_WIDTH - 19, 104, 19, 15, Component.literal(">"), NEXT_CURIOS)
                    .active = curioPage + 1 < curioPages;
        }
    }

    private void addActionButtons() {
        interaction = choice(7, 0, 56, "interaction", value -> resetRun(0), "attack", "use");
        EditBox ticks = input(0, "ticks", "interval_hint", 5);
        ticks.setFilter(value -> value.matches("[0-9]*"));
        CycleButton<String> cadence = choice(MODE_X, 0, 71, "cadence", value -> {
            showInput(ticks, value.equals("interval"));
            resetRun(0);
        }, "once", "continuous", "interval");
        runButton(0, () -> applyInteraction(cadence.getValue(), ticks));
        applyButton(1, "stop", button -> {
            if (sendAction(isAttack() ? ATTACK_STOP : USE_STOP, 0, 0)) {
                resetRun(0);
            }
        });

        CycleButton<String> movement = choice(MODE_X, 2, 71, "movement", value -> resetRun(2),
                "forward", "backward", "left", "right");
        runButton(2, () -> sendAction(switch (movement.getValue()) {
            case "forward" -> MOVE_FORWARD;
            case "backward" -> MOVE_BACKWARD;
            case "left" -> MOVE_LEFT;
            default -> MOVE_RIGHT;
        }, 0, 0));
        applyButton(3, "stop", button -> {
            if (sendAction(MOVE_STOP, 0, 0)) {
                resetRun(2);
            }
        });

        addAxisControls(4, true);
        addAxisControls(5, false);
        CycleButton<String> sneak = choice(MODE_X, 6, 71, "sneak", value -> resetRun(6), "yes", "no");
        runButton(6, () -> sendAction(sneak.getValue().equals("yes") ? SNEAK_ON : SNEAK_OFF, 0, 0));
        applyButton(7, "toggle", button -> sendAction(REFILL, 0, 0));
    }

    private boolean isAttack() {
        return interaction.getValue().equals("attack");
    }

    private boolean applyInteraction(String mode, EditBox input) {
        if (mode.equals("interval")) {
            try {
                int ticks = Integer.parseInt(input.getValue());
                if (ticks >= 1 && ticks <= MAX_INTERVAL) {
                    return sendAction(isAttack() ? ATTACK_INTERVAL : USE_INTERVAL, ticks, 0);
                }
            } catch (NumberFormatException ignored) {
            }
            inputError = actionText("invalid_interval");
            return false;
        }
        BotInventoryAction action = mode.equals("once")
                ? (isAttack() ? ATTACK_ONCE : USE_ONCE)
                : (isAttack() ? ATTACK_CONTINUOUS : USE_CONTINUOUS);
        return sendAction(action, 0, 0);
    }

    private void addAxisControls(int row, boolean yaw) {
        EditBox angle = input(row, "degrees", yaw ? "yaw_hint" : "pitch_hint", 12);
        angle.setFilter(value -> value.matches("[-+]?[0-9]*(\\.[0-9]*)?"));
        String[] options = yaw ? new String[]{"east", "south", "west", "north", "angle"}
                : new String[]{"up", "down", "forward", "angle"};
        CycleButton<String> axis = choice(MODE_X, row, 71, yaw ? "yaw" : "pitch", value -> {
            showInput(angle, value.equals("angle"));
            resetRun(row);
        }, options);
        runButton(row, () -> {
            String value = axis.getValue();
            if (value.equals("angle")) {
                return applyAngle(yaw, angle);
            }
            return sendAction(switch (value) {
                case "east" -> YAW_EAST;
                case "south" -> YAW_SOUTH;
                case "west" -> YAW_WEST;
                case "north" -> YAW_NORTH;
                case "up" -> PITCH_UP;
                case "down" -> PITCH_DOWN;
                default -> PITCH_FORWARD;
            }, 0, 0);
        });
    }

    private boolean applyAngle(boolean yaw, EditBox angle) {
        try {
            float degrees = Float.parseFloat(angle.getValue());
            if (Float.isFinite(degrees) && (yaw || degrees >= -90 && degrees <= 90)) {
                return sendAction(yaw ? YAW_ANGLE : PITCH_ANGLE, 0, degrees);
            }
        } catch (NumberFormatException ignored) {
        }
        inputError = actionText(yaw ? "invalid_yaw" : "invalid_pitch");
        return false;
    }

    private CycleButton<String> choice(int x, int row, int width, String label, Consumer<String> change,
                                       String... values) {
        return addRenderableWidget(CycleButton.<String>builder(this::actionText).withValues(values).displayOnlyValue()
                .create(leftPos + x, topPos + rowY(row), width, 16, actionText(label),
                        (widget, value) -> change.accept(value)));
    }

    private EditBox input(int row, String unit, String explanation, int maxLength) {
        Component tip = actionText(explanation);
        EditBox input = new EditBox(font, leftPos + INPUT_X, topPos + rowY(row), 47, 16, tip);
        input.setMaxLength(maxLength);
        input.setHint(actionText(unit));
        input.setTooltip(Tooltip.create(tip));
        previousInput[row] = input.getValue();
        input.setResponder(value -> {
            // The responder can also run when the caret moves.
            if (!value.equals(previousInput[row])) {
                previousInput[row] = value;
                resetRun(row);
            }
        });
        input.setVisible(false);
        return addRenderableWidget(input);
    }

    private void showInput(EditBox input, boolean show) {
        input.setVisible(show);
        if (!show) {
            input.setFocused(false);
        }
    }

    private void resetRun(int row) {
        runButtons[row].active = true;
        inputError = Component.empty();
    }

    private void runButton(int row, BooleanSupplier apply) {
        runButtons[row] = applyButton(row, "run", button -> {
            if (apply.getAsBoolean()) {
                button.active = false;
            }
        });
    }

    private Button applyButton(int row, String label, Button.OnPress apply) {
        Component text = actionText(label);
        int width = Math.max(31, font.width(text) + 10);
        return addRenderableWidget(Button.builder(text, apply)
                .bounds(leftPos + APPLY_X + 31 - width, topPos + rowY(row), width, 16).build());
    }

    private boolean sendAction(BotInventoryAction action, int ticks, float degrees) {
        if (minecraft == null || minecraft.getConnection() == null || !minecraft.getConnection().hasChannel(BotInventoryUi.TYPE)) {
            return false;
        }
        inputError = Component.empty();
        PacketDistributor.sendToServer(new BotInventoryUi(menu.containerId, action.ordinal(), ticks, degrees));
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (page == EQUIPMENT && button == 0 && hasShiftDown() && menu.getCarried().isEmpty()
                && shiftEquipmentClick(mouseX, mouseY)) {
            return true;
        }
        boolean handled = super.mouseClicked(mouseX, mouseY, button);
        if (handled && page == ACTIONS && getFocused() instanceof Button) {
            clearFocus();
        }
        return handled;
    }

    private boolean shiftEquipmentClick(double mouseX, double mouseY) {
        // A physical Shift-click uses a menu button. Sorting still uses ordinary slot packets.
        for (int index = 0; index < menu.slots.size(); index++) {
            Slot slot = menu.getSlot(index);
            if (slot.isActive() && slot.hasItem() && isHovering(slot.x, slot.y, 16, 16, mouseX, mouseY)) {
                send(SHIFT_EQUIPMENT + index);
                return true;
            }
        }
        return false;
    }

    private int rowY(int row) {
        return HELP_Y + actionHelp.size() * font.lineHeight + 14 + row * ROW_HEIGHT;
    }

    private int contentWidth() {
        return page == ACTIONS ? ACTION_WIDTH : STORAGE_WIDTH;
    }

    private int panelX() {
        return contentWidth() + 9;
    }

    private Button button(int x, int y, int width, int height, Component title, int command) {
        return addRenderableWidget(Button.builder(title, button -> send(command))
                .bounds(leftPos + x, topPos + y, width, height).build());
    }

    private Component actionText(String key) {
        return BotInventoryUi.text("action." + key);
    }

    private void send(int button) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float delta, int mouseX, int mouseY) {
        renderVanillaFrame(graphics);
        if (page == ACTIONS) {
            graphics.fill(leftPos + 6, topPos + 6, leftPos + imageWidth - 6, topPos + imageHeight - 6, ACTION_BACKGROUND);
            return;
        }
        for (Slot slot : menu.slots) {
            if (slot.isActive()) {
                graphics.blit(CONTAINER_TEXTURE, leftPos + slot.x - 1, topPos + slot.y - 1, 7, 17, 18, 18);
            }
        }
    }

    private void renderVanillaFrame(GuiGraphics graphics) {
        int edge = 4;
        int innerWidth = imageWidth - edge * 2;
        int innerHeight = imageHeight - edge * 2;
        int right = imageWidth - edge;
        int bottom = imageHeight - edge;
        int textureRight = 176 - edge;
        int textureBottom = 222 - edge;

        framePart(graphics, 0, 0, edge, edge, 0, 0, edge, edge);
        framePart(graphics, right, 0, edge, edge, textureRight, 0, edge, edge);
        framePart(graphics, 0, bottom, edge, edge, 0, textureBottom, edge, edge);
        framePart(graphics, right, bottom, edge, edge, textureRight, textureBottom, edge, edge);
        framePart(graphics, edge, 0, innerWidth, edge, edge, 0, 1, edge);
        framePart(graphics, edge, bottom, innerWidth, edge, edge, textureBottom, 1, edge);
        framePart(graphics, 0, edge, edge, innerHeight, 0, edge, edge, 1);
        framePart(graphics, right, edge, edge, innerHeight, textureRight, edge, edge, 1);
        framePart(graphics, edge, edge, innerWidth, innerHeight, edge, edge, 1, 1);
    }

    private void framePart(GuiGraphics graphics, int x, int y, int width, int height,
                           int u, int v, int textureWidth, int textureHeight) {
        graphics.blit(CONTAINER_TEXTURE, leftPos + x, topPos + y, width, height, (float) u, (float) v,
                textureWidth, textureHeight, 256, 256);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 8, 6, page == ACTIONS ? ACCENT : VANILLA_TEXT, false);
        if (page == ACTIONS) {
            renderActionLabels(graphics);
            return;
        }
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, VANILLA_TEXT, false);
        if (page == EQUIPMENT && !curios.isEmpty()) {
            graphics.drawString(font, BotInventoryUi.text("curios"), CURIO_COLUMN_X, 20, VANILLA_TEXT, false);
            if (curioPages > 1) {
                String count = (curioPage + 1) + "/" + curioPages;
                graphics.drawString(font, count, panelX() + (TAB_WIDTH - font.width(count)) / 2, 107, VANILLA_TEXT, false);
            }
        }
    }

    private void renderActionLabels(GuiGraphics graphics) {
        for (int line = 0; line < actionHelp.size(); line++) {
            graphics.drawString(font, actionHelp.get(line), 8, HELP_Y + line * font.lineHeight, TEXT, false);
        }
        int headerY = rowY(0) - 12;
        graphics.drawString(font, actionText("action"), 8, headerY, ACCENT, false);
        graphics.drawString(font, actionText("mode"), MODE_X, headerY, ACCENT, false);
        graphics.drawString(font, actionText("input"), INPUT_X, headerY, ACCENT, false);
        graphics.drawString(font, actionText(interaction.getValue()), 8, rowY(1) + 4, TEXT, false);
        actionLabel(graphics, "move", 2);
        actionLabel(graphics, "move", 3);
        actionLabel(graphics, "look_yaw", 4);
        actionLabel(graphics, "look_pitch", 5);
        actionLabel(graphics, "sneak", 6);
        actionLabel(graphics, "refill", 7);
        graphics.drawString(font, inputError, 8, imageHeight - 12, ERROR, false);
    }

    private void actionLabel(GuiGraphics graphics, String label, int row) {
        graphics.drawString(font, actionText(label), 8, rowY(row) + 4, TEXT, false);
    }

    @Override
    protected void renderSlot(GuiGraphics graphics, Slot slot) {
        if (page != ACTIONS) {
            super.renderSlot(graphics, slot);
        }
    }

    @Override
    protected void renderSlotHighlight(GuiGraphics graphics, Slot slot, int mouseX, int mouseY, float partialTick) {
        if (page != ACTIONS && slot != null && slot.isActive()) {
            super.renderSlotHighlight(graphics, slot, mouseX, mouseY, partialTick);
        }
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (page == ACTIONS) {
            return;
        }
        if (page == EQUIPMENT && hoveredSlot != null && !hoveredSlot.hasItem() && menu.getCarried().isEmpty()) {
            int index = curioIndex(hoveredSlot.index);
            if (index >= 0 && index < curios.size()) {
                String id = curios.get(index);
                graphics.renderTooltip(font, Component.translatableWithFallback("curios.identifier." + id, id),
                        mouseX, mouseY);
                return;
            }
        }
        super.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void slotClicked(Slot slot, int slotId, int mouseButton, ClickType type) {
        if (page != ACTIONS) {
            super.slotClicked(slot, slotId, mouseButton, type);
        }
    }

    public static final class Protected extends BotInventoryScreen {
        public Protected(ChestMenu menu, Inventory inventory, Component title, BotInventoryPage page,
                         int curioPage, int curioPages, List<String> curios) {
            super(menu, inventory, title, page, curioPage, curioPages, curios);
        }
    }
}

