package com.nipun.system.document.template;

import com.nipun.system.user.User;
import jakarta.persistence.*;
import lombok.*;

@ToString
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Entity(name = "document_templates")
@Table
public class Template {
    public static final String EMPTY_DOCUMENT_TITLE = "Empty Document";
    public static final String EMPTY_DOCUMENT_CONTENT = "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\"}]}";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private long id;

    @Column(name = "title")
    private String title;

    @Column(name = "template", columnDefinition = "LONGTEXT")
    private String template = EMPTY_DOCUMENT_CONTENT;

    /**
     * Owner of a personal template. {@code null} for system templates managed by admins.
     */
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    private User owner;

    public boolean isPersonal() {
        return owner != null;
    }

    public static Template emptyDocument() {
        var template = new Template();
        template.setTitle(EMPTY_DOCUMENT_TITLE);
        template.setTemplate(EMPTY_DOCUMENT_CONTENT);
        return template;
    }
}
