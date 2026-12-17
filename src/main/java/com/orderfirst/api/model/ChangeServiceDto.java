package com.orderfirst.api.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Modification d'options : options ajoutées (add), retirées (remove) et modifiées (modify, aucun cas aujourd'hui).
 * Préparé par le front ; le serveur le recalcule à la validation d'après la ligne et eligibleOptions.
 */
public class ChangeServiceDto {
    private List<ChangeServiceOption> add = new ArrayList<>();
    private List<ChangeServiceOption> remove = new ArrayList<>();
    private List<ChangeServiceOption> modify = new ArrayList<>();

    public ChangeServiceDto() {
    }

    public ChangeServiceDto(final List<ChangeServiceOption> add, final List<ChangeServiceOption> remove, final List<ChangeServiceOption> modify) {
        this.add = new ArrayList<>(add);
        this.remove = new ArrayList<>(remove);
        this.modify = new ArrayList<>(modify);
    }

    /** Options ajoutées et retirées d'un différentiel calculé par le serveur ; modify reste vide. */
    public static ChangeServiceDto of(final OptionsChange change) {
        return new ChangeServiceDto(change.getAdded().stream().map(ChangeServiceOption::of).toList(),
                change.getRemoved().stream().map(ChangeServiceOption::of).toList(), List.of());
    }

    public List<ChangeServiceOption> getModify() {
        return modify;
    }

    public void setModify(final List<ChangeServiceOption> modify) {
        this.modify = modify;
    }

    public List<ChangeServiceOption> getRemove() {
        return remove;
    }

    public void setRemove(final List<ChangeServiceOption> remove) {
        this.remove = remove;
    }

    public List<ChangeServiceOption> getAdd() {
        return add;
    }

    public void setAdd(final List<ChangeServiceOption> add) {
        this.add = add;
    }

    @Override
    public boolean equals(final Object o) {
        return this == o || o instanceof final ChangeServiceDto that
                && Objects.equals(add, that.add) && Objects.equals(remove, that.remove) && Objects.equals(modify, that.modify);
    }

    @Override
    public int hashCode() {
        return Objects.hash(add, remove, modify);
    }

    @Override
    public String toString() {
        return "ChangeServiceDto[add=" + add + ", remove=" + remove + ", modify=" + modify + "]";
    }
}
