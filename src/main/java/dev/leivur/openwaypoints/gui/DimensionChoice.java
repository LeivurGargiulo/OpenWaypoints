package dev.leivur.openwaypoints.gui;

import dev.leivur.openwaypoints.data.Dimensions;
import dev.leivur.ui.widget.Dropdown;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Dimension filter values shared by the list and the editor: "here", "all" or a dimension id. */
final class DimensionChoice {
    private DimensionChoice() {
    }

    static String label(String value) {
        return switch (value) {
            case "here" -> "Here";
            case "all" -> "All dims";
            case Dimensions.OVERWORLD -> "Overworld";
            case Dimensions.NETHER -> "Nether";
            case Dimensions.END -> "End";
            default -> Dimensions.shortName(value);
        };
    }

    static List<Dropdown.Option<String>> options(boolean withHere) {
        List<Dropdown.Option<String>> out = new ArrayList<>();
        if (withHere) out.add(new Dropdown.Option<>(Component.literal("Here (current)"), "here"));
        for (String d : new String[]{Dimensions.OVERWORLD, Dimensions.NETHER, Dimensions.END}) {
            out.add(new Dropdown.Option<>(Component.literal(label(d)), d));
        }
        if (withHere) out.add(new Dropdown.Option<>(Component.literal("All dims"), "all"));
        return out;
    }
}
