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
        put("Itself", "Próprio objeto", "Propio objeto", "Objet lui-même");
        put("Area Selection", "Área desenhada", "Área dibujada", "Zone dessinée");
        put("Reference Object", "Objeto de referência", "Objeto de referencia", "Objet de référence");
        put("Ext", "Externa", "Exterior", "Extérieure");
        put("Int", "Interna", "Interior", "Intérieure");
        put("Combine", "Combinar", "Combinar", "Combiner");
        put("Check validity", "Verificar validade", "Verificar validez", "Vérifier la validité");
        put("Forced Rest", "Restante forçado", "Resto forzado", "Reste forcé");
        put("Isolation Tool", "Isolação", "Aislamiento", "Isolation");
        put("GERBER", "GERBER", "GERBER", "GERBER");
        put("Single", "Placa única", "Placa única", "Carte unique");
        put("Panel", "Painel", "Panel", "Panneau");
        put("Kind", "Formato", "Tipo", "Format");
        put("M-Bites dia", "Diâmetro dos mouse bites", "Diámetro de mouse bites", "Diamètre des mouse bites");
        put("M-Bites spacing", "Espaçamento dos mouse bites", "Espaciado de mouse bites", "Espacement des mouse bites");
        put("Cutout Tool", "Recorte da placa (Cutout)", "Recorte de la placa (Cutout)", "Découpe de la carte (Cutout)");
        put("2 (L/R)", "2 (esquerda/direita)", "2 (izquierda/derecha)", "2 (gauche/droite)");
        put("2 (T/B)", "2 (topo/base)", "2 (arriba/abajo)", "2 (haut/bas)");
        put("4 (2×L/R)", "4 (2 à esquerda, 2 à direita)", "4 (2 izquierda, 2 derecha)", "4 (2 à gauche, 2 à droite)");
        put("4 (2×T/B)", "4 (2 no topo, 2 na base)", "4 (2 arriba, 2 abajo)", "4 (2 en haut, 2 en bas)");
        put("Gap size", "Largura da ponte", "Ancho del puente", "Largeur du pont");
        put("Drill slots overlap (%)", "Sobreposição dos rasgos (%)", "Solapamiento de ranuras (%)", "Recouvrement des rainures (%)");
        put("Tool change", "Troca de ferramenta", "Cambio de herramienta", "Changement d'outil");
        put("Tool change X,Y", "Posição X,Y da troca de ferramenta", "Posición X,Y del cambio de herramienta", "Position X,Y du changement d'outil");
        put("End move Z", "Altura do movimento final", "Altura del movimiento final", "Hauteur du mouvement final");
        put("End move X,Y", "Posição X,Y final", "Posición X,Y final", "Position X,Y finale");
        put("End X,Y", "Posição X,Y final", "Posición X,Y final", "Position X,Y finale");
        put("Preprocessor", "Pós-processador", "Postprocesador", "Post-processeur");
        put("Feed rapids", "Avanço rápido", "Avance rápido", "Avance rapide");
        put("Drilling Tool", "Furação (Drilling)", "Taladrado (Drilling)", "Perçage (Drilling)");
        put("Diameter", "Diâmetro", "Diámetro", "Diamètre");
        put("Drills", "Furos", "Taladros", "Perçages");
        put("Slots", "Rasgos", "Ranuras", "Rainures");
        put("Total Drills", "Total de furos", "Total de taladros", "Total des perçages");
        put("Total Slots", "Total de rasgos", "Total de ranuras", "Total des rainures");
        put("Focus/End Z", "Foco/Z final", "Foco/Z final", "Focus/Z final");
        put("Spot Dia", "Diâmetro do ponto", "Diámetro del punto", "Diamètre du point");
        put("Feed rate", "Avanço XY", "Avance XY", "Avance XY");
        put("V-Tip Dia", "Diâmetro da ponta V", "Diámetro de punta V", "Diamètre de pointe V");
        put("Calculators", "Calculadoras", "Calculadoras", "Calculatrices");
        put("Units Calculator", "Conversor de unidades", "Conversor de unidades", "Convertisseur d'unités");
        put("V-Shape Tool Calculator", "Calculadora de fresa em V", "Calculadora de fresa en V", "Calculateur d'outil en V");
        put("Tip Angle", "Ângulo da ponta", "Ángulo de la punta", "Angle de pointe");
        put("Calculate", "Calcular", "Calcular", "Calculer");
        put("ElectroPlating Calculator", "Calculadora de galvanoplastia", "Calculadora de galvanoplastia", "Calculateur de galvanoplastie");
        put("Dimensions", "Dimensões", "Dimensiones", "Dimensions");
        put("Board Length", "Comprimento da placa", "Largo de la placa", "Longueur de la carte");
        put("Board Width", "Largura da placa", "Ancho de la placa", "Largeur de la carte");
        put("Current Density (ASF)", "Densidade de corrente (ASF)", "Densidad de corriente (ASF)", "Densité de courant (ASF)");
        put("Copper Growth (µm)", "Crescimento do cobre (µm)", "Crecimiento del cobre (µm)", "Croissance du cuivre (µm)");
        put("Current (A)", "Corrente (A)", "Corriente (A)", "Courant (A)");
        put("Time (min)", "Tempo (min)", "Tiempo (min)", "Temps (min)");
        put("Generate Geometry for Drills", "Gerar Geometry para furos", "Generar Geometry para taladros", "Générer une Geometry pour les perçages");
        put("Generate Geometry for Slots", "Gerar Geometry para rasgos", "Generar Geometry para ranuras", "Générer une Geometry pour les rainures");
        put("drills", "furos", "taladros", "perçages");
        put("slots", "rasgos", "ranuras", "rainures");
        put("Cancelled.", "Cancelado.", "Cancelado.", "Annulé.");
        put("Box", "Caixa", "Caja", "Boîte");
        put("Side", "Lado", "Lado", "Côté");
        put("Include", "Incluir", "Incluir", "Inclure");
        put("Robber bar", "Barra de roubo", "Barra ladrona", "Barre de vol");
        put("Manual", "Manual", "Manual", "Manuel");
        put("Circular", "Circular", "Circular", "Circulaire");
        put("Pairs", "Pares", "Pares", "Paires");
        put("Rest Machining", "Usinagem do restante", "Mecanizado del resto", "Usinage du reste");
        put("Copper offset", "Afastamento do cobre", "Separación del cobre", "Écart au cuivre");
        put("Obj Type", "Tipo de objeto", "Tipo de objeto", "Type d'objet");
        put("Object", "Objeto", "Objeto", "Objet");
        put("Selection", "Seleção", "Selección", "Sélection");
        put("Operation", "Operação", "Operación", "Opération");
        put("Tool Dia", "Diâmetro da ferramenta", "Diámetro de herramienta", "Diamètre d'outil");
        put("TT", "Tipo", "Tipo", "Type");
        put("Optimal", "Ideal", "Óptimo", "Optimal");
        put("Reset Tool", "Restaurar ferramenta", "Restablecer herramienta", "Réinitialiser l'outil");
        put("Non-Copper Clearing", "Limpeza de cobre (NCC)", "Limpieza de cobre (NCC)", "Nettoyage du cuivre (NCC)");
        put("Parameters for", "Parâmetros de", "Parámetros de", "Paramètres de");
        put("Tool", "Ferramenta", "Herramienta", "Outil");
        put("No Tool Selected", "nenhuma ferramenta selecionada", "ninguna herramienta seleccionada", "aucun outil sélectionné");
        put("Multiple Tools", "várias ferramentas", "varias herramientas", "plusieurs outils");
        put("Tools Table", "Tabela de ferramentas", "Tabla de herramientas", "Tableau des outils");
        put("Add from DB", "Adicionar da base", "Añadir desde la base", "Ajouter depuis la base");
        put("Common Parameters", "Parâmetros comuns", "Parámetros comunes", "Paramètres communs");
        put("No", "Nenhuma", "Ninguno", "Aucun");
        put("Forward", "Crescente", "Ascendente", "Croissant");
        put("Reverse", "Decrescente", "Descendente", "Décroissant");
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
    /** Every glossary original of a caption: different terms can share one translation (No/None). */
    static java.util.List<String> originals(String caption) {
        if (caption == null) return java.util.List.of();
        boolean colon = caption.endsWith(":");
        String base = colon ? caption.substring(0, caption.length() - 1) : caption;
        if (TERMS.containsKey(base)) return java.util.List.of();
        var result = new java.util.ArrayList<String>();
        for (var key : TERMS.keySet())
            if (t(key).equals(base)) result.add(colon ? key + ":" : key);
        return result;
    }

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
