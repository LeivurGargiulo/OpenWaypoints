package dev.leivur.openwaypoints.gui;

import dev.leivur.openwaypoints.data.Dimensions;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Dimension filter values shared by the list and the folder manager: "here", "all" or a dimension id. */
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

    static List<DropdownScreen.Option<String>> options(boolean withHere) {
        List<DropdownScreen.Option<String>> out = new ArrayList<>();
        if (withHere) out.add(new DropdownScreen.Option<>(Component.literal("Here (current)"), "here"));
        for (String d : new String[]{Dimensions.OVERWORLD, Dimensions.NETHER, Dimensions.END}) {
            out.add(new DropdownScreen.Option<>(Component.literal(label(d)), d));
        }
        if (withHere) out.add(new DropdownScreen.Option<>(Component.literal("All dims"), "all"));
        return out;
    }
}
