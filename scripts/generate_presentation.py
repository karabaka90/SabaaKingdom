#!/usr/bin/env python3
"""
Génère docs/Royaume-Sabaa-Fonctionnalites.pptx — design soigné (palette, bandeaux, hiérarchie).
  pip install python-pptx
  python scripts/generate_presentation.py
"""

from pathlib import Path

try:
    from pptx import Presentation
    from pptx.dml.color import RGBColor
    from pptx.enum.shapes import MSO_SHAPE
    from pptx.enum.text import PP_ALIGN
    from pptx.util import Inches, Pt
except ImportError:
    raise SystemExit("Installez python-pptx : pip install python-pptx")

ROOT = Path(__file__).resolve().parents[1]
# Nouveau nom pour éviter l’erreur si l’ancien fichier est ouvert dans PowerPoint
OUT = ROOT / "docs" / "Royaume-Sabaa-Presentation.pptx"

# Palette « Royaume Sabaa » : vert profond, or, crème chaud
COL_BG = RGBColor(0xFB, 0xF8, 0xF3)
COL_HEADER = RGBColor(0x12, 0x4D, 0x42)
COL_GOLD = RGBColor(0xC9, 0x9A, 0x2E)
COL_TEXT = RGBColor(0x2A, 0x2A, 0x2A)
COL_TEXT_MUTED = RGBColor(0x55, 0x55, 0x55)
COL_WHITE = RGBColor(0xFF, 0xFF, 0xFF)


def _set_slide_background(slide, color: RGBColor) -> None:
    fill = slide.background.fill
    fill.solid()
    fill.fore_color.rgb = color


def _add_header_bar(slide, prs, height_in=1.22) -> None:
    bar = slide.shapes.add_shape(
        MSO_SHAPE.RECTANGLE, 0, 0, prs.slide_width, Inches(height_in)
    )
    bar.fill.solid()
    bar.fill.fore_color.rgb = COL_HEADER
    bar.line.fill.background()


def _add_gold_accent(slide, top_in: float) -> None:
    line = slide.shapes.add_shape(
        MSO_SHAPE.RECTANGLE,
        Inches(0.55),
        Inches(top_in),
        Inches(1.85),
        Inches(0.06),
    )
    line.fill.solid()
    line.fill.fore_color.rgb = COL_GOLD
    line.line.fill.background()


def add_cover_slide(prs: Presentation) -> None:
    slide = prs.slides.add_slide(prs.slide_layouts[6])
    _set_slide_background(slide, COL_BG)

    # Bandeau décoratif bas
    foot = slide.shapes.add_shape(
        MSO_SHAPE.RECTANGLE,
        0,
        prs.slide_height - Inches(0.35),
        prs.slide_width,
        Inches(0.35),
    )
    foot.fill.solid()
    foot.fill.fore_color.rgb = COL_HEADER
    foot.line.fill.background()

    # Titre principal
    box = slide.shapes.add_textbox(
        Inches(0.75), Inches(1.85), Inches(8.5), Inches(1.35)
    )
    tf = box.text_frame
    tf.word_wrap = True
    p = tf.paragraphs[0]
    p.text = "Royaume de Sabaa"
    p.font.size = Pt(44)
    p.font.bold = True
    p.font.color.rgb = COL_HEADER
    p.font.name = "Calibri Light"

    p2 = tf.add_paragraph()
    p2.text = "مملكة سبأ"
    p2.font.size = Pt(36)
    p2.font.color.rgb = COL_GOLD
    p2.space_before = Pt(8)

    sub = slide.shapes.add_textbox(
        Inches(0.75), Inches(3.55), Inches(8.5), Inches(1.2)
    )
    stf = sub.text_frame
    stf.word_wrap = True
    sp = stf.paragraphs[0]
    sp.text = "Quiz islamique multijoueur en temps réel"
    sp.font.size = Pt(22)
    sp.font.color.rgb = COL_TEXT_MUTED
    sp2 = stf.add_paragraph()
    sp2.text = "Présentation produit — fonctionnalités clés"
    sp2.font.size = Pt(18)
    sp2.font.italic = True
    sp2.font.color.rgb = COL_TEXT_MUTED
    sp2.space_before = Pt(12)

    tag = slide.shapes.add_textbox(
        Inches(0.75), Inches(6.35), Inches(8.5), Inches(0.5)
    )
    ttf = tag.text_frame
    tp = ttf.paragraphs[0]
    tp.text = "Infoclick · 2026"
    tp.font.size = Pt(12)
    tp.font.color.rgb = COL_TEXT_MUTED


def add_agenda_slide(prs: Presentation) -> None:
    slide = prs.slides.add_slide(prs.slide_layouts[6])
    _set_slide_background(slide, COL_BG)
    _add_header_bar(slide, prs)

    tb = slide.shapes.add_textbox(Inches(0.55), Inches(0.38), Inches(8.9), Inches(0.75))
    p = tb.text_frame.paragraphs[0]
    p.text = "Sommaire"
    p.font.size = Pt(30)
    p.font.bold = True
    p.font.color.rgb = COL_WHITE

    items = [
        "Vue d’ensemble & expérience joueur",
        "Lobby, quiz live & scoring",
        "MalekGPT — assistant documentaire",
        "Tarification & administration",
        "Qualité, légal & technique",
    ]
    body = slide.shapes.add_textbox(Inches(0.85), Inches(1.5), Inches(8.3), Inches(5.5))
    tf = body.text_frame
    tf.word_wrap = True
    for i, line in enumerate(items):
        para = tf.paragraphs[0] if i == 0 else tf.add_paragraph()
        para.text = f"{i + 1}.  {line}"
        para.font.size = Pt(20)
        para.font.color.rgb = COL_TEXT
        para.space_after = Pt(14)
        para.level = 0


def add_content_slide(
    prs: Presentation,
    title: str,
    bullets: list[str],
    emoji: str = "",
) -> None:
    slide = prs.slides.add_slide(prs.slide_layouts[6])
    _set_slide_background(slide, COL_BG)
    _add_header_bar(slide, prs)

    display_title = f"{emoji}  {title}" if emoji else title
    tb = slide.shapes.add_textbox(Inches(0.55), Inches(0.36), Inches(8.9), Inches(0.82))
    p = tb.text_frame.paragraphs[0]
    p.text = display_title
    p.font.size = Pt(26)
    p.font.bold = True
    p.font.color.rgb = COL_WHITE
    p.font.name = "Calibri Light"

    _add_gold_accent(slide, 1.28)

    body = slide.shapes.add_textbox(Inches(0.75), Inches(1.48), Inches(8.5), Inches(5.55))
    tf = body.text_frame
    tf.word_wrap = True
    tf.margin_left = Inches(0.08)
    for i, line in enumerate(bullets):
        para = tf.paragraphs[0] if i == 0 else tf.add_paragraph()
        para.text = f"▸  {line}"
        para.font.size = Pt(17)
        para.font.color.rgb = COL_TEXT
        para.space_after = Pt(11)
        para.line_spacing = 1.2


def add_highlight_slide(prs: Presentation, title: str, lines: list[str]) -> None:
    """Slide « carte » avec points courts pour respirer visuellement."""
    slide = prs.slides.add_slide(prs.slide_layouts[6])
    _set_slide_background(slide, COL_BG)
    _add_header_bar(slide, prs)

    tb = slide.shapes.add_textbox(Inches(0.55), Inches(0.36), Inches(8.9), Inches(0.82))
    p = tb.text_frame.paragraphs[0]
    p.text = title
    p.font.size = Pt(28)
    p.font.bold = True
    p.font.color.rgb = COL_WHITE

    _add_gold_accent(slide, 1.28)

    # Deux colonnes visuelles (boîtes)
    w = Inches(4.1)
    left_x = Inches(0.65)
    right_x = Inches(5.25)
    y = Inches(1.45)
    h = Inches(2.35)

    for idx, (line, x) in enumerate(zip(lines[:2], [left_x, right_x])):
        card = slide.shapes.add_shape(MSO_SHAPE.ROUNDED_RECTANGLE, x, y, w, h)
        card.fill.solid()
        card.fill.fore_color.rgb = RGBColor(0xFF, 0xFF, 0xFE)
        card.line.color.rgb = RGBColor(0xE0, 0xD8, 0xCC)
        card.line.width = Pt(1)

        tbox = slide.shapes.add_textbox(x + Inches(0.2), y + Inches(0.25), w - Inches(0.4), h - Inches(0.35))
        tf = tbox.text_frame
        tf.word_wrap = True
        par = tf.paragraphs[0]
        par.text = line
        par.font.size = Pt(15)
        par.font.color.rgb = COL_TEXT
        par.line_spacing = 1.15

    if len(lines) > 2:
        full = slide.shapes.add_textbox(Inches(0.65), Inches(4.0), Inches(8.7), Inches(2.9))
        tf = full.text_frame
        for i, line in enumerate(lines[2:]):
            para = tf.paragraphs[0] if i == 0 else tf.add_paragraph()
            para.text = f"▸  {line}"
            para.font.size = Pt(16)
            para.font.color.rgb = COL_TEXT
            para.space_after = Pt(8)


def add_closing_slide(prs: Presentation) -> None:
    slide = prs.slides.add_slide(prs.slide_layouts[6])
    _set_slide_background(slide, COL_BG)

    band = slide.shapes.add_shape(
        MSO_SHAPE.RECTANGLE,
        Inches(1.25),
        Inches(2.4),
        Inches(7.5),
        Inches(2.75),
    )
    band.fill.solid()
    band.fill.fore_color.rgb = COL_HEADER
    band.line.fill.background()

    tb = slide.shapes.add_textbox(Inches(1.4), Inches(2.85), Inches(7.2), Inches(1.9))
    tf = tb.text_frame
    p = tf.paragraphs[0]
    p.text = "Merci"
    p.font.size = Pt(40)
    p.font.bold = True
    p.font.color.rgb = COL_WHITE
    p.alignment = PP_ALIGN.CENTER

    p2 = tf.add_paragraph()
    p2.text = "Questions & démonstration"
    p2.font.size = Pt(22)
    p2.font.color.rgb = RGBColor(0xEE, 0xE8, 0xDD)
    p2.space_before = Pt(16)
    p2.alignment = PP_ALIGN.CENTER

    foot = slide.shapes.add_textbox(Inches(0.75), Inches(6.2), Inches(8.5), Inches(0.6))
    fp = foot.text_frame.paragraphs[0]
    fp.text = "Royaume de Sabaa · Infoclick · 2026"
    fp.font.size = Pt(12)
    fp.font.color.rgb = COL_TEXT_MUTED
    fp.alignment = PP_ALIGN.CENTER


def main() -> None:
    prs = Presentation()
    prs.slide_width = Inches(10)
    prs.slide_height = Inches(7.5)

    add_cover_slide(prs)
    add_agenda_slide(prs)

    add_content_slide(
        prs,
        "Une expérience complète",
        [
            "Quiz multijoueur en direct : narrateur + participants sur mobile ou desktop",
            "Questions via IA (OpenAI) avec repli intelligent sur une banque locale",
            "Interface soignée, bilingue / trilingue (FR · AR · EN) et thème visuel dédié",
            "MalekGPT : assistant RAG sur vos documents (fiqh mālikite, Muwatta…)",
        ],
        "✦",
    )

    add_content_slide(
        prs,
        "Accueil & sessions",
        [
            "Création de session : prénom, langue, niveau de difficulté",
            "Rejoindre avec un code session ou un lien /join/:sessionId",
            "Lien facturation optionnel pour quotas et crédits IA",
        ],
        "◎",
    )

    add_content_slide(
        prs,
        "Lobby & partie en direct",
        [
            "Réglages : 10 ou 20 questions, timer, score fixe ou bonus vitesse, verrouillage des réponses",
            "Invitation : lien partageable + QR code pour les joueurs",
            "Lancement synchronisé : la génération des questions part au « Commencer la partie »",
            "En jeu : QCM, chrono, révélation des bonnes réponses, classement live",
        ],
        "⚡",
    )

    add_highlight_slide(
        prs,
        "Temps réel & équité",
        [
            "WebSocket (STOMP) : narrateur et joueurs toujours synchronisés",
            "Scoring configurable avant le premier envoi de question",
        ],
    )

    add_content_slide(
        prs,
        "MalekGPT",
        [
            "Panneau chat accessible depuis l’accueil (FAB)",
            "Réponses contraintes aux sources PDF indexées",
            "Aide intégrée avec exemples de questions",
        ],
        "📖",
    )

    add_content_slide(
        prs,
        "Monétisation",
        [
            "Page Tarifs : Free, Pro, Team + packs de crédits IA",
            "Paiements Stripe (abonnement & crédits) quand le mode est activé",
            "Mode « illimité gratuit » piloté depuis le dashboard admin",
        ],
        "💳",
    )

    add_content_slide(
        prs,
        "Dashboard administrateur",
        [
            "Connexion sécurisée (identifiants serveur)",
            "Statistiques : sessions, joueurs, réponses, activité hebdomadaire",
            "Pilotage : mode génération IA / fallback, mode billing",
            "Réclamations & signalements sur la banque de questions, correction inline",
        ],
        "⬢",
    )

    add_content_slide(
        prs,
        "Qualité & conformité",
        [
            "Signalement des questions banque (email + message)",
            "Suivi des signalements (lu / correction) côté admin",
            "Mentions légales & politique de confidentialité",
        ],
        "✓",
    )

    add_content_slide(
        prs,
        "Stack & qualité logicielle",
        [
            "Front : React, Vite, Bootstrap, WebSocket STOMP",
            "Back : Spring Boot 3, JPA, Spring AI / OpenAI, LangChain4j",
            "Données : H2 (dev) ou PostgreSQL (production)",
            "Sécurité Spring sur le dashboard et outils sensibles",
            "Tests E2E Playwright (scénarios démo) : npm run test:e2e",
        ],
        "⚙",
    )

    add_closing_slide(prs)

    OUT.parent.mkdir(parents=True, exist_ok=True)
    prs.save(OUT)
    print(f"Écrit : {OUT}")


if __name__ == "__main__":
    main()
