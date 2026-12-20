package org.flatcam.fx;

import java.util.*;

/**
 * CNC/CAM terms from docs/interface/GLOSSARIO_TRADUCAO.md (rule A): the displayed caption is translated,
 * the English original stays reachable for help lookup and is shown in the tooltip title.
 * Saved values, ids and G-code are never touched; this only maps display captions.
 */
final class UiTerms {
    // English original -> {pt-BR, es, fr}
    private static final Map<String, String[]> TERMS = new LinkedHashMap<>();
    static {
        put("Cut Z", "Profundidade de corte", "Profundidad de corte", "Profondeur de coupe");
        put("Multi-Depth", "Várias passadas", "Varias pasadas", "Plusieurs passes");
        put("Depth / Pass", "Profundidade por passada", "Profundidad por pasada", "Profondeur par passe");
        put("Travel Z", "Altura de deslocamento", "Altura de desplazamiento", "Hauteur de déplacement");
        put("Start Z", "Altura inicial", "Altura inicial", "Hauteur initiale");
        put("End Z", "Altura final", "Altura final", "Hauteur finale");
        put("Tool change Z", "Altura de troca de ferramenta", "Altura de cambio de herramienta", "Hauteur de changement d'outil");
        put("Over Z", "Altura de passagem", "Altura de paso", "Hauteur de passage");
        put("Offset Z", "Compensação Z", "Compensación Z", "Décalage Z");
        put("Feedrate XY", "Avanço XY", "Avance XY", "Avance XY");
        put("Feedrate Z", "Avanço Z", "Avance Z", "Avance Z");
        put("Feedrate Rapids", "Avanço rápido", "Avance rápido", "Avance rapide");
        put("Spindle RPM", "Rotação do spindle (RPM)", "Velocidad del husillo (RPM)", "Vitesse de broche (RPM)");
        put("Dwell", "Pausa", "Pausa", "Temporisation");
        put("Dwell Time", "Tempo de pausa", "Tiempo de pausa", "Durée de temporisation");
        put("Extra Cut", "Corte extra", "Corte extra", "Coupe supplémentaire");
        put("Strategy", "Estratégia", "Estrategia", "Stratégie");
        put("Dia", "Ø", "Ø", "Ø");
        put("Custom", "Personalizado", "Personalizado", "Personnalisé");
        put("Climb", "Concordante", "Concordante", "En avalant");
        put("Conventional", "Convencional", "Convencional", "En opposition");
        put("Both", "Ambos", "Ambos", "Les deux");
        put("V-Dia", "Diâmetro da ponta V", "Diámetro de punta V", "Diamètre de pointe V");
        put("V-Angle", "Ângulo da ponta", "Ángulo de punta", "Angle de pointe");
        put("Tool Type", "Tipo de ferramenta", "Tipo de herramienta", "Type d'outil");
        put("Rough", "Desbaste", "Desbaste", "Ébauche");
        put("Iso", "Isolação", "Aislamiento", "Isolation");
        put("Finish", "Acabamento", "Acabado", "Finition");
        put("Tool Offset", "Compensação da ferramenta", "Compensación de herramienta", "Décalage d'outil");
        put("Path", "Na linha", "Sobre la línea", "Sur la ligne");
        put("In", "Por dentro", "Por dentro", "Intérieur");
        put("Out", "Por fora", "Por fuera", "Extérieur");
        put("Custom Offset", "Compensação personalizada", "Compensación personalizada", "Décalage personnalisé");
        put("Feedrate X-Y", "Avanço XY", "Avance XY", "Avance XY");
        put("Extra Cut Length", "Comprimento do corte extra", "Longitud del corte extra", "Longueur de coupe supplémentaire");
        put("Drill Slots", "Fresar rasgos", "Fresar ranuras", "Fraiser les rainures");
        put("Overlap (%)", "Sobreposição (%)", "Solapamiento (%)", "Recouvrement (%)");
        put("Last Drill", "Último furo", "Última perforación", "Dernier perçage");
        put("Passes", "Passadas", "Pasadas", "Passes");
        put("Milling Type", "Sentido de fresamento", "Sentido de fresado", "Sens de fraisage");
        put("Follow", "Seguir a trilha", "Seguir la pista", "Suivre la piste");
        put("Isolation Type", "Tipo de isolação", "Tipo de aislamiento", "Type d'isolation");
        put("Full", "Completa", "Completo", "Complète");
        put("Exterior", "Externa", "Exterior", "Extérieure");
        put("Interior", "Interna", "Interior", "Intérieure");
        put("Offset", "Deslocamento", "Desplazamiento", "Décalage");
        put("Offset Value", "Valor do deslocamento", "Valor del desplazamiento", "Valeur du décalage");
        put("Method", "Método", "Método", "Méthode");
        put("Standard", "Padrão", "Estándar", "Standard");
        put("Seed", "Semente", "Semilla", "Germe");
        put("Lines", "Linhas", "Líneas", "Lignes");
        put("Laser_lines", "Linhas laser", "Líneas láser", "Lignes laser");
        put("Combo", "Combinado", "Combinado", "Combiné");
        put("Connect", "Conectar", "Conectar", "Connecter");
        put("Contour", "Contorno", "Contorno", "Contour");
        put("Clear", "Limpeza", "Limpieza", "Nettoyage");
        put("Isolation", "Isolação", "Aislamiento", "Isolation");
        put("Margin", "Margem", "Margen", "Marge");
        put("Gap Size", "Largura da ponte", "Ancho del puente", "Largeur du pont");
        put("Gaps", "Pontes", "Puentes", "Ponts");
        put("None", "Nenhuma", "Ninguno", "Aucun");
        put("Convex Shape", "Forma convexa", "Forma convexa", "Forme convexe");
        put("Gap Type", "Tipo de ponte", "Tipo de puente", "Type de pont");
        put("Bridge", "Ponte", "Puente", "Pont");
        put("Thin", "Fina", "Fino", "Fin");
        put("M-Bites", "Mouse bites", "Mouse bites", "Mouse bites");
        put("Thin Depth", "Profundidade das pontes finas", "Profundidad de puentes finos", "Profondeur des ponts fins");
        put("M-Bites Diameter", "Diâmetro dos mouse bites", "Diámetro de mouse bites", "Diamètre des mouse bites");
        put("M-Bites Spacing", "Espaçamento dos mouse bites", "Espaciado de mouse bites", "Espacement des mouse bites");
        put("General", "Geral", "General", "Général");
        put("Milling", "Fresamento", "Fresado", "Fraisage");
        put("Drilling", "Furação", "Taladrado", "Perçage");
        put("Paint", "Pintura", "Pintura", "Peinture");
        put("Cutout", "Recorte", "Recorte", "Découpe");
    }
    private static void put(String en, String pt, String es, String fr) { TERMS.put(en, new String[]{pt, es, fr}); }

    private UiTerms() { }

    /** Translate an English caption; a trailing ":" is kept. Unknown captions are returned unchanged. */
    static String t(String english) {
        if (english == null) return null;
        boolean colon = english.endsWith(":");
        String base = colon ? english.substring(0, english.length() - 1) : english;
        String[] row = TERMS.get(base);
        if (row == null) return english;
        String out = switch (I18n.language()) {
            case PT_BR -> row[0];
            case ES -> row[1];
            case FR -> row[2];
            default -> base;
        };
        return colon ? out + ":" : out;
    }

    /** English original of a displayed caption (suffix ":" tolerated), or null when it is not a translated term. */
    static String original(String caption) {
        if (caption == null) return null;
        boolean colon = caption.endsWith(":");
        String base = colon ? caption.substring(0, caption.length() - 1) : caption;
        if (TERMS.containsKey(base)) return null;
        for (var key : TERMS.keySet())
            if (t(key).equals(base)) return colon ? key + ":" : key;
        return null;
    }
}
