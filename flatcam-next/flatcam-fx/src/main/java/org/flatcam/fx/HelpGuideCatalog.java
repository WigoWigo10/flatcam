package org.flatcam.fx;

import java.util.List;

/** Authored, offline instructions for the implemented FX workflows. IDs are independent of language. */
final class HelpGuideCatalog {
    record Topic(String id, String group, String icon, List<String> related) {
        Topic { related=List.copyOf(related); }
        String text(String part) { return I18n.text(key(part)); }
        String key(String part) { return "guide.topic."+id+"."+part; }
        String title() { return text("title"); }
        String category() { return I18n.text("guide.group."+group); }
        boolean matches(String query) {
            return PreferencesSearch.matches(query, title(),category(),plain("summary"),plain("before"),
                    plain("steps"),plain("check"),plain("note"),text("keywords"));
        }
        /** Text without the [[control-id]] figure marks. */
        String plain(String part) { return GuideFigures.plain(text(part));
        }
    }
    static final List<String> PARTS=List.of("title","summary","before","steps","check","note","keywords");
    static final List<Topic> TOPICS=List.of(
            new Topic("workflow","start","help.png",List.of("import","panelize","cnc")),
            new Topic("import","start","folder32.png",List.of("outline","panelize","sided","rules","projects")),
            new Topic("outline","prepare","geometry32.png",List.of("panelize","ncc","cutout")),
            new Topic("panelize","prepare","panelize32.png",List.of("outline","isolation","ncc","cutout","drilling")),
            new Topic("sided","prepare","doubleside32.png",List.of("panelize","drilling","calibration","cnc")),
            new Topic("isolation","cam","iso_16.png",List.of("ncc","cnc")),
            new Topic("ncc","cam","ncc16.png",List.of("isolation","paint","cnc","troubleshooting")),
            new Topic("cutout","cam","cut16_bis.png",List.of("cnc","panelize")),
            new Topic("drilling","cam","drill32.png",List.of("panelize","milling","cnc")),
            new Topic("paint","cam","paint20_1.png",List.of("ncc","cnc")),
            new Topic("milling","cam","milling_tool32.png",List.of("drilling","cnc")),
            new Topic("calibration","prepare","calibrate_32.png",List.of("sided","fiducials","drilling","cnc")),
            new Topic("rules","prepare","rules32.png",List.of("import","isolation","optimal","thieving","troubleshooting")),
            new Topic("solderpaste","finish","solderpastebis32.png",List.of("cnc","projects")),
            new Topic("fiducials","prepare","fiducials_32.png",List.of("sided","thieving","calibration")),
            new Topic("thieving","prepare","copperfill32.png",List.of("fiducials","rules")),
            new Topic("optimal","prepare","open_excellon32.png",List.of("isolation","rules")),
            new Topic("calculators","finish","calculator24.png",List.of("isolation","cnc")),
            new Topic("cnc","finish","cnc32.png",List.of("code","projects","solderpaste","calculators","troubleshooting")),
            new Topic("code","finish","code_editor32.png",List.of("cnc","projects")),
            new Topic("projects","finish","project_save32.png",List.of("workflow","cnc")),
            new Topic("troubleshooting","start","bug32.png",List.of("import","panelize","ncc","cnc")));
    private HelpGuideCatalog() { }
    static Topic find(String id) { return TOPICS.stream().filter(t->t.id().equals(id)).findFirst().orElse(null); }
    static List<Topic> search(String query) { return TOPICS.stream().filter(t->t.matches(query)).toList(); }
}
