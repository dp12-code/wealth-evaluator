package com.wealthevaluator;

import java.util.List;
import java.util.Map;

public class AccountData {
    public String accountHash;
    public String displayName;
    public boolean isMember;
    public long updatedAt;
    public Map<String, Integer> inventory;
    public Map<String, Integer> equipment;
    public Map<String, Integer> bank;
    public List<OfferData> offers;
    public Map<String, Integer> geCollectionBox;
    public Map<String, Integer> bondPouch;
}
