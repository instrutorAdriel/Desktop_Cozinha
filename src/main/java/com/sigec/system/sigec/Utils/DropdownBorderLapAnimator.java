package com.sigec.system.sigec.Utils;

import javafx.animation.AnimationTimer;
import javafx.animation.Interpolator;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

import java.util.ArrayList;
import java.util.List;

/**
 * Animação de contorno (lap) para menus Dropdown da sidebar.
 * Contorna o botão principal, desce pela lateral esquerda do submenu e
 * projeta uma linha horizontal sob CADA opção visível do submenu.
 */
public final class DropdownBorderLapAnimator {

    private static final double PAD = 4.0;
    private static final double CORNER_RADIUS = 6.0;
    private static final double DURATION_SECONDS = 0.50;
    private static final double ALTURA_ITEM_PADRAO = 36.0;
    private static final Interpolator EASE = Interpolator.SPLINE(0.2, 0.0, 0.2, 1.0);

    private DropdownBorderLapAnimator() {
    }

    public static void animarDropdown(Button btn, Pane submenu) {
        if (btn == null) {
            return;
        }
        if (ButtonBorderLapAnimator.isAnimating(btn)) {
            return;
        }
        ButtonBorderLapAnimator.cancelarAnimacaoAtiva();

        Pane parent = (btn.getParent() instanceof Pane p) ? p : null;
        if (parent == null) {
            aplicarEstilosImediatos(btn, submenu);
            return;
        }

        if (submenu != null) {
            submenu.setVisible(true);
            submenu.setManaged(true);
        }
        parent.applyCss();
        parent.layout();
        if (submenu != null) {
            submenu.applyCss();
            submenu.layout();
        }

        double w = btn.getWidth() > 0 ? btn.getWidth() : (btn.getPrefWidth() > 0 ? btn.getPrefWidth() : 185.0);
        double h = btn.getHeight() > 0 ? btn.getHeight() : (btn.getPrefHeight() > 0 ? btn.getPrefHeight() : 40.0);
        double r = CORNER_RADIUS;

        List<Button> opcoes = coletarOpcoes(submenu);

        double subH = (submenu != null && submenu.getHeight() > 0) ? submenu.getHeight()
                : (submenu != null ? submenu.prefHeight(w) : ALTURA_ITEM_PADRAO * 2);
        if (subH <= 0) {
            subH = Math.max(ALTURA_ITEM_PADRAO * 2, opcoes.size() * ALTURA_ITEM_PADRAO);
        }

        double btnY = btn.getLayoutY();
        double subY = (submenu != null && submenu.getLayoutY() > btnY) ? submenu.getLayoutY() : (btnY + h);
        final double verticalOffset = Math.max(h, subY - btnY);
        final double totalH = verticalOffset + subH;

        double canvasW = w + PAD * 2 + 10.0;
        double canvasH = totalH + PAD * 2 + 10.0;

        Canvas canvas = new Canvas(canvasW, canvasH);
        canvas.setManaged(false);
        canvas.setMouseTransparent(true);
        canvas.layoutXProperty().bind(btn.layoutXProperty().subtract(PAD));
        canvas.layoutYProperty().bind(btn.layoutYProperty().subtract(PAD));
        parent.getChildren().add(canvas);

        GraphicsContext gc = canvas.getGraphicsContext2D();

        btn.setStyle("-fx-border-color: transparent; -fx-background-color: linear-gradient(to right, #005bb5, #1877f2); -fx-effect: dropshadow(three-pass-box, rgba(24, 119, 242, 0.4), 12, 0.4, 0, 0);");
        if (submenu != null) {
            submenu.setStyle("-fx-border-color: transparent;");
            for (Button subBtn : opcoes) {
                subBtn.setStyle("-fx-border-color: transparent;");
            }
        }

        double x0 = PAD + 3.0;
        double y0 = PAD + 1.5;
        double x1 = PAD + w - 1.5;
        double y1 = PAD + h - 1.0;
        double ySubBottom = PAD + totalH - 1.0;

        // Ramificações dinâmicas: uma linha sob cada opção do submenu
        final List<Double> yRamos = calcularRamos(opcoes, verticalOffset, ySubBottom);

        double l1 = (x1 - x0) - 2 * r;
        double l2 = (Math.PI / 2) * r;
        double l3 = (y1 - y0) - 2 * r;
        double l4 = (Math.PI / 2) * r;
        double l5 = (x1 - x0) - 2 * r;
        double l6 = (Math.PI / 2) * r;
        double l7Dropdown = Math.max(30.0, ySubBottom - (y0 + r));

        double sLeftTop = l1 + l2 + l3 + l4 + l5 + l6;
        double sTotal = sLeftTop + l7Dropdown;

        double sStartTail = 0.0;
        double sEndTail = sLeftTop - (l6 * 0.2);
        double sStartHead = l1;
        double sEndHead = sTotal;

        long startNano = System.nanoTime();

        Runnable cleanup = () -> {
            if (canvas.getParent() instanceof Pane p) {
                p.getChildren().remove(canvas);
            }
            btn.setStyle(null);
            if (!btn.getStyleClass().contains("btn-dropdown-ativo")) {
                btn.getStyleClass().add("btn-dropdown-ativo");
            }
            if (submenu != null) {
                submenu.setStyle(null);
                for (Button subBtn : opcoes) {
                    subBtn.setStyle(null);
                }
                if (!submenu.getStyleClass().contains("submenu-lateral-ativo")) {
                    submenu.getStyleClass().add("submenu-lateral-ativo");
                }
            }
        };

        AnimationTimer timer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                try {
                    double t = Math.max(0.0, Math.min(1.0, (now - startNano) / 1_000_000_000.0 / DURATION_SECONDS));
                    double easeT = EASE.interpolate(0.0, 1.0, t);

                    gc.clearRect(0, 0, canvasW, canvasH);

                    double sTail = sStartTail + easeT * (sEndTail - sStartTail);
                    double sHead = sStartHead + easeT * (sEndHead - sStartHead);

                    double thickness = 2.2;
                    if (t >= 0.55) {
                        double growT = Math.min(1.0, (t - 0.55) / 0.45);
                        thickness = 2.2 + EASE.interpolate(0.0, 1.0, growT) * 3.8;
                    }

                    Color coreColor = Color.web("#f3ad50").interpolate(Color.web("#ff9800"), easeT);
                    Color glowColor = Color.color(coreColor.getRed(), coreColor.getGreen(), coreColor.getBlue(), 0.38);

                    drawDropdownStrokeSegment(gc, sTail, sHead, thickness + 4.0, glowColor,
                            x0, y0, x1, y1, r, l1, l2, l3, l4, l5, l6, l7Dropdown);
                    drawDropdownStrokeSegment(gc, sTail, sHead, thickness, coreColor,
                            x0, y0, x1, y1, r, l1, l2, l3, l4, l5, l6, l7Dropdown);

                    double yCurrentHead = y0 + r;
                    if (sHead > sLeftTop) {
                        double spineDist = sHead - sLeftTop;
                        yCurrentHead = (y0 + r) + (spineDist / l7Dropdown) * (ySubBottom - (y0 + r));
                    }
                    drawDropdownBranches(gc, yCurrentHead, x0, x1, yRamos, glowColor, 3.2);
                    drawDropdownBranches(gc, yCurrentHead, x0, x1, yRamos, coreColor, 1.2);

                    if (t >= 1.0) {
                        stop();
                        ButtonBorderLapAnimator.finalizarAnimacaoAtiva();
                    }
                } catch (Exception ex) {
                    stop();
                    ButtonBorderLapAnimator.finalizarAnimacaoAtiva();
                }
            }
        };

        ButtonBorderLapAnimator.registrarAnimacaoAtiva(canvas, btn, timer, cleanup);
        timer.start();
    }

    /** Botões visíveis do submenu (filhos diretos). */
    private static List<Button> coletarOpcoes(Pane submenu) {
        List<Button> lista = new ArrayList<>();
        if (submenu == null) {
            return lista;
        }
        for (Node child : submenu.getChildren()) {
            if (child instanceof Button b && b.isVisible() && b.isManaged()) {
                lista.add(b);
            }
        }
        return lista;
    }

    /** Calcula o Y (no canvas) da base de cada opção do submenu. */
    private static List<Double> calcularRamos(List<Button> opcoes, double verticalOffset, double ySubBottom) {
        List<Double> ys = new ArrayList<>();
        for (int i = 0; i < opcoes.size(); i++) {
            Button b = opcoes.get(i);
            double base = b.getBoundsInParent().getMaxY();
            if (base <= 0) {
                base = (i + 1) * ALTURA_ITEM_PADRAO; // fallback se o layout ainda não foi calculado
            }
            ys.add(Math.min(PAD + verticalOffset + base, ySubBottom));
        }
        return ys;
    }

    private static void aplicarEstilosImediatos(Button btn, Pane submenu) {
        if (!btn.getStyleClass().contains("btn-dropdown-ativo")) {
            btn.getStyleClass().add("btn-dropdown-ativo");
        }
        if (submenu != null && !submenu.getStyleClass().contains("submenu-lateral-ativo")) {
            submenu.getStyleClass().add("submenu-lateral-ativo");
        }
    }

    private static void drawDropdownBranches(GraphicsContext gc, double yHead, double x0, double x1,
                                             List<Double> yRamos, Color color, double width) {
        gc.save();
        gc.setStroke(color);
        gc.setLineWidth(width);
        gc.setLineCap(StrokeLineCap.ROUND);
        for (double y : yRamos) {
            if (yHead >= y) {
                double tr = Math.min(1.0, Math.max(0.0, (yHead - y) / 10.0));
                gc.strokeLine(x0, y, x0 + tr * (x1 - x0), y);
            }
        }
        gc.restore();
    }

    private static void drawDropdownStrokeSegment(GraphicsContext gc, double sStart, double sEnd, double thickness,
                                                  Color color, double x0, double y0, double x1, double y1, double r,
                                                  double l1, double l2, double l3, double l4, double l5, double l6, double l7Dropdown) {
        if (sEnd <= sStart) {
            return;
        }
        gc.save();
        gc.setStroke(color);
        gc.setLineWidth(thickness);
        gc.setLineCap(StrokeLineCap.ROUND);
        gc.setLineJoin(StrokeLineJoin.ROUND);
        gc.beginPath();

        Point2D p0 = pointAt(sStart, x0, y0, x1, y1, r, l1, l2, l3, l4, l5, l6, l7Dropdown);
        gc.moveTo(p0.getX(), p0.getY());
        for (double s = sStart + 2.0; s < sEnd; s += 2.0) {
            Point2D p = pointAt(s, x0, y0, x1, y1, r, l1, l2, l3, l4, l5, l6, l7Dropdown);
            gc.lineTo(p.getX(), p.getY());
        }
        Point2D pEnd = pointAt(sEnd, x0, y0, x1, y1, r, l1, l2, l3, l4, l5, l6, l7Dropdown);
        gc.lineTo(pEnd.getX(), pEnd.getY());

        gc.stroke();
        gc.restore();
    }

    private static Point2D pointAt(double s, double x0, double y0, double x1, double y1, double r,
                                   double l1, double l2, double l3, double l4, double l5, double l6, double l7Dropdown) {
        if (s <= l1) {
            return new Point2D((x0 + r) + s, y1);
        }
        s -= l1;
        if (s <= l2) {
            double a = (Math.PI / 2) - (s / r);
            return new Point2D((x1 - r) + r * Math.cos(a), (y1 - r) + r * Math.sin(a));
        }
        s -= l2;
        if (s <= l3) {
            return new Point2D(x1, (y1 - r) - s);
        }
        s -= l3;
        if (s <= l4) {
            double a = -(s / r);
            return new Point2D((x1 - r) + r * Math.cos(a), (y0 + r) + r * Math.sin(a));
        }
        s -= l4;
        if (s <= l5) {
            return new Point2D((x1 - r) - s, y0);
        }
        s -= l5;
        if (s <= l6) {
            double a = -(Math.PI / 2) - (s / r);
            return new Point2D((x0 + r) + r * Math.cos(a), (y0 + r) + r * Math.sin(a));
        }
        s -= l6;
        double u = Math.min(1.0, Math.max(0.0, s / l7Dropdown));
        return new Point2D(x0, (y0 + r) + u * l7Dropdown);
    }
}
