package com.fantasyclouds.lose_blood.client;

import com.fantasyclouds.lose_blood.LoseBlood;
import com.fantasyclouds.lose_blood.data.RoleProfile;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import com.lowdragmc.lowdraglib2.gui.ui.style.StyleOrigin;
import com.lowdragmc.lowdraglib2.gui.ui.styletemplate.Sprites;
import com.lowdragmc.lowdraglib2.math.Size;
import net.minecraft.text.Text;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** LDLib2 forms are local drafts; only the server can commit an edit. */
final class RoleEditorScreen extends ModularUIScreen {
    private static final Field CAPACITY = new Field(
            BigDecimal.valueOf(RoleProfile.MIN_CAPACITY), BigDecimal.valueOf(RoleProfile.MAX_CAPACITY), null, false);

    record Snapshot(long revision, String selected, JsonObject roles, JsonObject baseline,
                    Map<String, Map<String, Field>> fields) {
        static Snapshot parse(String json) {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            JsonObject roles = root.getAsJsonObject("roles");
            String selected = root.get("selected").getAsString();
            if (!roles.has(selected)) {
                selected = roles.keySet().stream().sorted().findFirst().orElse(null);
            }
            Map<String, Map<String, Field>> fields = new LinkedHashMap<>();
            root.getAsJsonObject("fields").entrySet().forEach(disease -> {
                Map<String, Field> inputs = new LinkedHashMap<>();
                disease.getValue().getAsJsonObject().entrySet().forEach(entry -> {
                    JsonObject meta = entry.getValue().getAsJsonObject();
                    inputs.put(entry.getKey(), new Field(meta.get("min").getAsBigDecimal(),
                            meta.get("max").getAsBigDecimal(), meta.get("default").getAsBigDecimal(),
                            meta.has("integer") && meta.get("integer").getAsBoolean()));
                });
                fields.put(disease.getKey(), Collections.unmodifiableMap(inputs));
            });
            return new Snapshot(root.get("revision").getAsLong(), selected, roles,
                    root.has("baseline") ? root.getAsJsonObject("baseline") : new JsonObject(),
                    Collections.unmodifiableMap(fields));
        }
    }

    private record Field(BigDecimal min, BigDecimal max, BigDecimal fallback, boolean integer) {
        BigDecimal parse(String raw) {
            if (raw.length() > 64) {
                throw new NumberFormatException();
            }
            BigDecimal result = new BigDecimal(raw.trim());
            if (Math.abs((long) result.scale()) > 100 || result.compareTo(min) < 0 || result.compareTo(max) > 0) {
                throw new NumberFormatException();
            }
            return integer ? new BigDecimal(result.toBigIntegerExact()) : result;
        }

        Text hint() {
            String key = integer ? "integer_range" : "range";
            return tr(key, displayNumber(min), displayNumber(max));
        }
    }

    private static final class Draft {
        final JsonObject base;
        final Map<String, Map<String, String>> values = new LinkedHashMap<>();
        final List<String> lines = new ArrayList<>();
        String capacity;

        Draft(JsonObject base, JsonObject valuesFrom, Map<String, Map<String, Field>> fields) {
            this.base = base;
            capacity = valuesFrom.get("blood_capacity").getAsString();
            JsonObject diseases = valuesFrom.getAsJsonObject("diseases");
            fields.forEach((id, schema) -> {
                JsonObject disease = diseases.getAsJsonObject(id);
                Map<String, String> valuesForDisease = new LinkedHashMap<>();
                schema.keySet().forEach(key -> valuesForDisease.put(key,
                        disease != null && disease.has(key) ? disease.get(key).getAsString() : ""));
                values.put(id, valuesForDisease);
            });
            valuesFrom.getAsJsonArray("presentation").forEach(value -> lines.add(value.getAsString()));
        }
    }

    private final UIElement root;
    private final UIElement pickerRow = vertical();
    private final UIElement form = vertical();
    private final UIElement lineList = vertical();
    private final UIElement actions = row();
    private final ScrollerView scroll = new ScrollerView();
    private final Label status = label(Text.empty());
    private final Map<String, Draft> drafts = new LinkedHashMap<>();
    private final List<UIElement> editable = new ArrayList<>();
    private Snapshot snapshot;
    private Snapshot deferred;
    private String selected;
    private boolean waiting;
    private boolean succeeded;
    private int waitingTicks;
    private boolean needsReopen;
    private Draft pristine;

    RoleEditorScreen(Snapshot snapshot) {
        this(snapshot, vertical());
    }

    private RoleEditorScreen(Snapshot snapshot, UIElement root) {
        super(ModularUI.of(UI.of(root, size -> Size.of(Math.min(380, Math.max(1, size.width - 12)),
                Math.min(320, Math.max(1, size.height - 12))))).shouldCloseOnKeyInventory(false), tr("title"));
        this.root = root;
        this.snapshot = snapshot;
        this.selected = snapshot.selected();
        build();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (waiting && ++waitingTicks >= 20 * 15) {
            requireReopen(tr("timeout"));
        }
    }

    @Override
    public void close() {
        if (!waiting) {
            super.close();
        } else {
            setStatus(tr("pending"));
        }
    }

    private void build() {
        root.layout(l -> l.paddingAll(7).gapAll(4));
        root.style(s -> s.background(Sprites.BORDER_DARK));
        scroll.layout(l -> l.flexGrow(1).minHeight(0).minWidth(0));
        scroll.scrollerStyle(s -> s.mode(ScrollerMode.VERTICAL));
        form.layout(l -> l.widthPercent(100).paddingRight(4).gapAll(5));
        scroll.addScrollViewChild(form);
        status.textStyle(s -> s.textWrap(TextWrap.WRAP).textColor(0xFFE4E4E4));
        root.addChildren(label(tr("title")), pickerRow, scroll, status, actions);
        rebuildPicker();
        rebuildForm();
        rebuildActions();
    }

    private void rebuildPicker() {
        pickerRow.clearAllChildren();
        if (selected == null) {
            return;
        }
        var selector = new Selector<String>();
        selector.setCandidates(snapshot.roles().keySet().stream().sorted().toList());
        selector.setSelected(selected, false);
        selector.setOnValueChanged(id -> {
            if (waiting || id.equals(selected)) {
                return;
            }
            selected = id;
            setStatus(deferred == null ? tr("role_selected", id) : tr("new_snapshot"));
            rebuildForm();
            rebuildActions();
        });
        selector.layout(l -> l.widthPercent(100));
        pickerRow.addChildren(label(tr("role")), selector);
    }

    private void rebuildForm() {
        form.clearAllChildren();
        lineList.clearAllChildren();
        editable.clear();
        if (selected == null) {
            form.addChild(label(tr("no_roles")));
            return;
        }
        JsonObject role = snapshot.roles().getAsJsonObject(selected);
        pristine = new Draft(role, role, snapshot.fields());
        Draft draft = drafts.getOrDefault(selected, pristine);
        form.addChild(numberControl(tr("blood_capacity"), draft.capacity, CAPACITY, null,
                value -> { draft.capacity = value; markDraft(draft); }));
        JsonObject packRole = snapshot.baseline().getAsJsonObject(selected);
        JsonObject packDiseases = packRole == null ? null : packRole.getAsJsonObject("diseases");
        snapshot.fields().forEach((disease, fields) -> {
            JsonObject packDisease = packDiseases == null ? null : packDiseases.getAsJsonObject(disease);
            form.addChild(label(tr("disease", Text.translatableWithFallback(
                    "lose_blood.editor.disease." + disease.replace(':', '.'), disease))));
            fields.forEach((key, field) -> {
                Text name = fieldName(key);
                String current = draft.values.getOrDefault(disease, Map.of()).getOrDefault(key, "");
                BigDecimal inherited = packDisease != null && packDisease.has(key)
                        ? packDisease.get(key).getAsBigDecimal() : field.fallback();
                form.addChild(numberControl(name, current, field, inherited, value -> {
                    draft.values.computeIfAbsent(disease, ignored -> new LinkedHashMap<>()).put(key, value);
                    markDraft(draft);
                }));
            });
        });
        form.addChildren(label(tr("presentation")), lineList);
        lineList.layout(l -> l.gapAll(3));
        rebuildLines(draft);
    }

    private void rebuildLines(Draft draft) {
        // Drop old row references while retaining the field controls rendered above the list.
        editable.removeIf(lineList::isAncestorOf);
        lineList.clearAllChildren();
        for (int i = 0; i < draft.lines.size(); i++) {
            int index = i;
            var line = row();
            TextField text = input(draft.lines.get(i), value -> {
                draft.lines.set(index, value);
                markDraft(draft);
            });
            text.style(s -> s.tooltips(tr("line_hint", index + 1, RoleProfile.MAX_LINE_LENGTH)));
            grow(text);
            var up = control(Text.literal("↑"), tr("up"), () -> moveLine(draft, index, index - 1));
            var down = control(Text.literal("↓"), tr("down"), () -> moveLine(draft, index, index + 1));
            var remove = control(Text.literal("−"), tr("remove"), () -> {
                draft.lines.remove(index);
                markDraft(draft);
                rebuildLines(draft);
            });
            up.setActive(index > 0 && !waiting);
            down.setActive(index < draft.lines.size() - 1 && !waiting);
            line.addChildren(label(Text.literal(Integer.toString(index + 1))), text, up, down, remove);
            lineList.addChild(line);
        }
        Button add = button(tr("add"), () -> {
            if (draft.lines.size() < RoleProfile.MAX_LINES) {
                draft.lines.add("");
                markDraft(draft);
                rebuildLines(draft);
            }
        });
        add.setActive(draft.lines.size() < RoleProfile.MAX_LINES && !waiting);
        lineList.addChild(add);
    }

    private void moveLine(Draft draft, int from, int to) {
        Collections.swap(draft.lines, from, to);
        markDraft(draft);
        rebuildLines(draft);
    }

    private UIElement numberControl(Text name, String value, Field field, BigDecimal inherited, Consumer<String> change) {
        TextField input = input(value, change);
        input.layout(l -> l.width(90).height(15));
        input.style(s -> s.tooltips(field.hint()));
        if (inherited != null) {
            input.getTextFieldStyle().placeholder(tr("default", displayNumber(inherited)));
        }
        UIElement row = row();
        Label label = label(name);
        label.layout(l -> l.flexGrow(1).flexShrink(1).minWidth(0));
        row.addChildren(label, input);
        return row;
    }

    private TextField input(String value, Consumer<String> change) {
        TextField input = new TextField().setAnyString().setText(value, false);
        input.setTextResponder(text -> {
            if (!waiting) {
                change.accept(text);
            }
        });
        input.layout(l -> l.height(15));
        input.setActive(!waiting);
        editable.add(input);
        return input;
    }

    private void markDraft(Draft draft) {
        drafts.put(selected, draft);
    }

    private void rebuildActions() {
        actions.clearAllChildren();
        if (selected != null) {
            Button save = button(tr("save"), this::save);
            save.setActive(!waiting && !needsReopen && deferred == null);
            actions.addChild(save);
            if (!waiting && deferred == null && snapshot.baseline().has(selected)) {
                actions.addChild(button(tr("baseline"), this::loadBaseline));
            }
            if (!waiting && deferred != null) {
                actions.addChild(button(tr("reload"), () -> {
                    drafts.clear();
                    install(deferred, tr("reloaded"));
                }));
            }
        }
        var close = button(tr("close"), this::close);
        close.setActive(!waiting);
        actions.addChild(close);
    }

    private void loadBaseline() {
        JsonObject base = snapshot.roles().getAsJsonObject(selected);
        drafts.put(selected, new Draft(base, snapshot.baseline().getAsJsonObject(selected), snapshot.fields()));
        rebuildForm();
        setStatus(tr("baseline_loaded"));
    }

    private void save() {
        if (waiting || selected == null || needsReopen || deferred != null) {
            return;
        }
        Draft draft = drafts.getOrDefault(selected, pristine);
        if (!draft.base.equals(snapshot.roles().getAsJsonObject(selected))) {
            setStatus(tr("stale_draft"));
            return;
        }
        JsonObject role = draft.base.deepCopy();
        try {
            role.addProperty("blood_capacity", CAPACITY.parse(draft.capacity));
        } catch (IllegalArgumentException | ArithmeticException exception) {
            setStatus(tr("invalid_number", tr("blood_capacity"), CAPACITY.hint()));
            return;
        }
        JsonObject diseases = role.getAsJsonObject("diseases");
        for (var disease : snapshot.fields().entrySet()) {
            JsonObject values = diseases.getAsJsonObject(disease.getKey());
            if (values == null) {
                values = new JsonObject();
            }
            for (var field : disease.getValue().entrySet()) {
                String raw = draft.values.getOrDefault(disease.getKey(), Map.of()).getOrDefault(field.getKey(), "");
                if (raw.isBlank()) {
                    values.remove(field.getKey());
                    continue;
                }
                try {
                    values.addProperty(field.getKey(), field.getValue().parse(raw));
                } catch (IllegalArgumentException | ArithmeticException exception) {
                    setStatus(tr("invalid_number", fieldName(field.getKey()), field.getValue().hint()));
                    return;
                }
            }
            if (values.isEmpty()) {
                diseases.remove(disease.getKey());
            } else {
                diseases.add(disease.getKey(), values);
            }
        }
        if (draft.lines.size() > RoleProfile.MAX_LINES) {
            setStatus(tr("too_many_lines", RoleProfile.MAX_LINES));
            return;
        }
        JsonArray lines = new JsonArray();
        for (int i = 0; i < draft.lines.size(); i++) {
            String line = draft.lines.get(i);
            if (line.length() > RoleProfile.MAX_LINE_LENGTH || line.chars().anyMatch(Character::isISOControl)) {
                setStatus(tr("line_too_long", i + 1, RoleProfile.MAX_LINE_LENGTH));
                return;
            }
            lines.add(line);
        }
        role.add("presentation", lines);
        if (!RoleEditorNetworking.canSave()) {
            setStatus(tr("cannot_send"));
            return;
        }
        JsonObject payload = new JsonObject();
        payload.addProperty("revision", snapshot.revision());
        payload.addProperty("id", selected);
        payload.add("role", role);
        try {
            RoleEditorNetworking.save(payload.toString());
            waiting = true;
            waitingTicks = 0;
            succeeded = false;
            pickerRow.setActive(false);
            editable.forEach(el -> el.setActive(false));
            setStatus(tr("pending"));
            rebuildActions();
        } catch (RuntimeException exception) {
            LoseBlood.LOGGER.warn("Could not send the Lose Blood role edit", exception);
            requireReopen(tr("cannot_send"));
        }
    }

    void receiveOpen(Snapshot incoming) {
        if (waiting) {
            if (incoming.revision() > snapshot.revision()
                    && (deferred == null || incoming.revision() >= deferred.revision())) {
                deferred = incoming;
                completeSaveIfReady();
            }
        } else if (drafts.isEmpty()) {
            install(incoming, Text.empty());
        } else if (incoming.revision() >= snapshot.revision()) {
            deferred = incoming;
            setStatus(tr("new_snapshot"));
            rebuildActions();
        }
    }

    void receiveResult(boolean success, String message) {
        Text response = Text.literal(message);
        if (!waiting) {
            if (!success) {
                setStatus(tr("server_rejected", response));
            }
            return;
        }
        if (!success) {
            waiting = false;
            succeeded = false;
            unlockForm();
            setStatus(tr("server_rejected", response));
            rebuildActions();
            return;
        }
        succeeded = true;
        setStatus(tr("syncing"));
        completeSaveIfReady();
    }

    private void completeSaveIfReady() {
        if (succeeded && deferred != null) {
            drafts.remove(selected);
            install(deferred, tr("saved"));
        }
    }

    private void install(Snapshot incoming, Text message) {
        snapshot = incoming;
        if (selected == null || !snapshot.roles().has(selected)) {
            selected = snapshot.selected();
        }
        drafts.keySet().retainAll(snapshot.roles().keySet());
        deferred = null;
        needsReopen = false;
        waiting = false;
        succeeded = false;
        pickerRow.setActive(true);
        rebuildPicker();
        rebuildForm();
        setStatus(message);
        rebuildActions();
    }

    void snapshotError(Text error) {
        requireReopen(error);
    }

    private void requireReopen(Text error) {
        waiting = false;
        succeeded = false;
        needsReopen = true;
        unlockForm();
        setStatus(error);
        rebuildActions();
    }

    private void unlockForm() {
        pickerRow.setActive(true);
        // Inputs and row actions were disabled, but the draft remains untouched.
        rebuildForm();
    }

    private void setStatus(Text message) {
        status.setValue(message);
    }

    private Button control(Text text, Text tooltip, Runnable click) {
        Button button = button(text, click);
        button.layout(l -> l.width(17).height(14));
        button.style(s -> s.tooltips(tooltip));
        editable.add(button);
        return button;
    }

    private Button button(Text text, Runnable click) {
        Button button = new Button().setText(text).setOnClick(event -> {
            if (!waiting) {
                click.run();
            }
        });
        button.layout(l -> l.height(15).paddingAll(2));
        return button;
    }

    private static Label label(Text text) {
        return new Label().setValue(text);
    }

    private static void grow(UIElement element) {
        element.layout(l -> l.flexGrow(1).flexShrink(1).minWidth(0));
    }

    private static UIElement row() {
        return new UIElement().lss("flex-direction", "row", StyleOrigin.INLINE)
                .layout(l -> l.gapAll(3));
    }

    private static UIElement vertical() {
        return new UIElement().lss("flex-direction", "column", StyleOrigin.INLINE);
    }

    private static Text tr(String key, Object... args) {
        return Text.translatable("lose_blood.editor." + key, args);
    }

    private static Text fieldName(String key) {
        return Text.translatableWithFallback("lose_blood.editor.field." + key, key);
    }

    private static String displayNumber(BigDecimal number) {
        return number.stripTrailingZeros().toPlainString();
    }
}
