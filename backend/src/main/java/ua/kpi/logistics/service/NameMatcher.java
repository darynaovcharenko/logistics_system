package ua.kpi.logistics.service;

import org.springframework.stereotype.Component;
import ua.kpi.logistics.entity.Item;
import ua.kpi.logistics.entity.MilitaryUnit;

import java.util.ArrayList;
import java.util.List;

@Component
public class NameMatcher {

    public Item matchItem(String name, List<Item> items) {
        List<String> names = new ArrayList<>();
        List<String> aliases = new ArrayList<>();
        for (Item it : items) {
            names.add(it.getName());
            aliases.add(it.getAliases());
        }
        int i = TextSimilarity.bestMatch(name, names, aliases, 0.75);
        return i < 0 ? null : items.get(i);
    }

    public MilitaryUnit matchUnit(String name, List<MilitaryUnit> units) {
        String n = TextSimilarity.norm(name);
        for (MilitaryUnit u : units) {
            if (TextSimilarity.norm(u.getName()).equals(n)) return u;
        }
        return null;
    }
}
