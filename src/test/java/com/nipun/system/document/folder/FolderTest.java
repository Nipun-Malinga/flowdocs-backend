package com.nipun.system.document.folder;

import com.nipun.system.document.base.Document;
import com.nipun.system.document.base.exceptions.DocumentNotFoundException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FolderTest {
    @Test
    void reparentingUpdatesBothParentsAndPreservesDescendants() {
        var source = new Folder();
        var target = new Folder();
        var moving = new Folder();
        var child = new Folder();
        var document = new Document();
        source.addSubFolder(moving);
        moving.addSubFolder(child);
        child.addDocument(document);

        moving.moveTo(target);

        assertThat(source.getSubFolders()).isEmpty();
        assertThat(target.getSubFolders()).containsExactly(moving);
        assertThat(moving.getParentFolder()).isSameAs(target);
        assertThat(moving.getSubFolders()).containsExactly(child);
        assertThat(child.getDocuments()).containsExactly(document);
        assertThat(document.getFolder()).isSameAs(child);
    }

    @Test
    void rejectsCyclesThroughBothMoveAndAddBeforeChangingRelationships() {
        var root = new Folder();
        var child = new Folder();
        var grandchild = new Folder();
        root.addSubFolder(child);
        child.addSubFolder(grandchild);

        assertThatThrownBy(() -> root.moveTo(root)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> root.moveTo(grandchild)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> grandchild.addSubFolder(root)).isInstanceOf(IllegalArgumentException.class);

        assertThat(root.getParentFolder()).isNull();
        assertThat(root.getSubFolders()).containsExactly(child);
        assertThat(child.getParentFolder()).isSameAs(root);
        assertThat(child.getSubFolders()).containsExactly(grandchild);
        assertThat(grandchild.getSubFolders()).isEmpty();
    }

    @Test
    void detachingAndMovingToRootKeepParentCollectionsConsistent() {
        var parent = new Folder();
        var child = new Folder();
        parent.addSubFolder(child);

        child.removeFromParent();
        child.removeFromParent();
        assertThat(child.getParentFolder()).isNull();
        assertThat(parent.getSubFolders()).isEmpty();

        parent.addSubFolder(child);
        child.moveTo(null);
        assertThat(child.getParentFolder()).isNull();
        assertThat(parent.getSubFolders()).isEmpty();
    }

    @Test
    void documentAdditionAndMovesMaintainBothSidesOfTheRelationship() {
        var source = new Folder();
        var target = new Folder();
        var document = new Document();
        source.addDocument(document);

        source.moveDocument(document, target);
        target.moveDocument(document, target);

        assertThat(source.getDocuments()).isEmpty();
        assertThat(target.getDocuments()).containsExactly(document);
        assertThat(document.getFolder()).isSameAs(target);

        source.addDocument(document);
        assertThat(target.getDocuments()).isEmpty();
        assertThat(source.getDocuments()).containsExactly(document);
        assertThat(document.getFolder()).isSameAs(source);
    }

    @Test
    void documentRemovalDetachesTheDocument() {
        var folder = new Folder();
        var document = new Document();
        folder.addDocument(document);

        folder.removeDocument(document);

        assertThat(folder.getDocuments()).isEmpty();
        assertThat(document.getFolder()).isNull();
    }

    @Test
    void removingOrMovingDocumentFromWrongFolderLeavesRelationshipsUnchanged() {
        var actual = new Folder();
        var wrongSource = new Folder();
        var target = new Folder();
        var document = new Document();
        actual.addDocument(document);

        assertThatThrownBy(() -> wrongSource.removeDocument(document)).isInstanceOf(DocumentNotFoundException.class);
        assertThatThrownBy(() -> wrongSource.moveDocument(document, target)).isInstanceOf(DocumentNotFoundException.class);

        assertThat(document.getFolder()).isSameAs(actual);
        assertThat(actual.getDocuments()).containsExactly(document);
        assertThat(wrongSource.getDocuments()).isEmpty();
        assertThat(target.getDocuments()).isEmpty();
    }
}
