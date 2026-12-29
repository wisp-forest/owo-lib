package io.wispforest.uwu.client.braid.test;

import io.wispforest.owo.braid.core.Color;
import io.wispforest.owo.braid.core.Insets;
import io.wispforest.owo.braid.framework.BuildContext;
import io.wispforest.owo.braid.framework.proxy.WidgetState;
import io.wispforest.owo.braid.framework.widget.StatefulWidget;
import io.wispforest.owo.braid.framework.widget.TeleportKey;
import io.wispforest.owo.braid.framework.widget.Widget;
import io.wispforest.owo.braid.widgets.basic.Box;
import io.wispforest.owo.braid.widgets.basic.EmptyWidget;
import io.wispforest.owo.braid.widgets.basic.Padding;
import io.wispforest.owo.braid.widgets.checkbox.Checkbox;
import io.wispforest.owo.braid.widgets.flex.Row;

public class TeleportationTest extends StatefulWidget {
    @Override
    public WidgetState<?> createState() {
        return new State();
    }

    public static class State extends WidgetState<TeleportationTest> {
        private final TeleportKey key = new TeleportKey();
        private boolean teleport = false;

        @Override
        public Widget build(BuildContext context) {
            var theWidget = new TeleportingWidget().key(key);

            return new Row(
                new Checkbox(
                    teleport,
                    c -> setState(() -> teleport = c)
                ),
                new Box(
                    Color.RED,
                    new Padding(
                        Insets.all(8),
                        new Box(
                            Color.GREEN,
                            new Padding(
                                Insets.all(8),
                                teleport ? theWidget : EmptyWidget.INSTANCE
                            )
                        )
                    )
                ),
                new Box(
                    Color.BLUE,
                    new Padding(
                        Insets.all(8),
                        !teleport ? theWidget : EmptyWidget.INSTANCE
                    )
                )
            );
        }
    }
}

class TeleportingWidget extends StatefulWidget {
    @Override
    public WidgetState<?> createState() {
        return new State();
    }

    public static class State extends WidgetState<TeleportingWidget> {
        boolean checked = false;

        @Override
        public Widget build(BuildContext context) {
            return new Checkbox(checked, c -> setState(() -> checked = c));
        }
    }
}
