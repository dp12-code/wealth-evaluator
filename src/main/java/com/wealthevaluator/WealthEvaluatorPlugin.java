package com.wealthevaluator;

import com.google.gson.Gson;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.*;
import net.runelite.api.events.*;
import net.runelite.client.RuneLite;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.ImageUtil;

import javax.inject.Inject;
import javax.swing.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

@Slf4j
@PluginDescriptor(name = "Wealth Evaluator")
public class WealthEvaluatorPlugin extends Plugin
{
	static final File DATA_DIR = new File(RuneLite.RUNELITE_DIR, "wealth-evaluator");

	@Inject
	private Client client;

	@Inject
	private ItemManager itemManager;

	@Inject
	private Gson gson;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private WealthEvaluatorPanel panel;

	// GE collection container IDs per slot (discovered empirically via ItemContainerChanged logging)
	private static final int[] GE_COLLECT_IDS = {518, 519, 520, 521, 522, 523, 539, 540};
	// Bond pouch container ID
	private static final int BOND_POUCH_ID = 536;

	private NavigationButton navButton;

	private boolean dirty = false;
	private Map<String, Integer> savedBank = new HashMap<>();
	private Map<String, Integer> savedGeCollectionBox = new HashMap<>();
	private Map<String, Integer> savedBondPouch = new HashMap<>();

	@Override
	protected void startUp()
	{
		DATA_DIR.mkdirs();

		final BufferedImage icon = ImageUtil.loadImageResource(WealthEvaluatorPlugin.class, "icon.png");
		SwingUtilities.invokeLater(() ->
		{
			try
			{
				panel.init();
			}
			catch (Exception e)
			{
				log.error("Failed to initialise Wealth Evaluator panel", e);
			}
			navButton = NavigationButton.builder()
				.tooltip("Wealth Evaluator")
				.icon(icon)
				.priority(6)
				.panel(panel)
				.build();
			clientToolbar.addNavigation(navButton);
		});

		log.debug("Wealth Evaluator started");
	}

	@Override
	protected void shutDown()
	{
		if (client.getGameState() == GameState.LOGGED_IN)
		{
			flush();
		}
		SwingUtilities.invokeLater(() ->
		{
			clientToolbar.removeNavigation(navButton);
			panel.deinit();
		});
		log.debug("Wealth Evaluator stopped");
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGGED_IN)
		{
			loadSavedData();
			dirty = true;
		}
	}

	@Subscribe
	public void onGrandExchangeOfferChanged(GrandExchangeOfferChanged event)
	{
		dirty = true;
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		int id = event.getContainerId();
		if (id == InventoryID.INVENTORY.getId() || id == InventoryID.EQUIPMENT.getId())
		{
			dirty = true;
		}
		else if (id == InventoryID.BANK.getId())
		{
			savedBank = parseContainer(event.getItemContainer());
			dirty = true;
		}
		else if (id == BOND_POUCH_ID)
		{
			savedBondPouch = parseContainer(event.getItemContainer());
			dirty = true;
		}
		else if (isGeCollectId(id))
		{
			updateSavedGeCollectionBox();
			dirty = true;
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		if (dirty)
		{
			dirty = false;
			flush();
		}
	}

	private void loadSavedData()
	{
		long hash = client.getAccountHash();
		if (hash == -1)
		{
			return;
		}

		File dataFile = new File(DATA_DIR, hash + ".json");
		if (!dataFile.exists())
		{
			return;
		}

		try
		{
			String json = new String(Files.readAllBytes(dataFile.toPath()), StandardCharsets.UTF_8);
			AccountData existing = gson.fromJson(json, AccountData.class);
			if (existing != null)
			{
				if (existing.bank != null) savedBank = existing.bank;
				if (existing.geCollectionBox != null) savedGeCollectionBox = existing.geCollectionBox;
				if (existing.bondPouch != null) savedBondPouch = existing.bondPouch;
			}
		}
		catch (Exception e)
		{
			log.warn("Failed to load existing data for {}", hash, e);
		}
	}

	private void flush()
	{
		long hash = client.getAccountHash();
		if (hash == -1)
		{
			return;
		}

		AccountData data = buildAccountData(hash);
		String json = gson.toJson(data);

		File dataFile = new File(DATA_DIR, hash + ".json");
		File tmp = new File(DATA_DIR, hash + ".json.tmp");

		try
		{
			Files.write(tmp.toPath(), json.getBytes(StandardCharsets.UTF_8));
			Files.move(tmp.toPath(), dataFile.toPath(),
				StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			panel.refresh();
		}
		catch (IOException e)
		{
			log.warn("Failed to write data for {}", hash, e);
		}
	}

	private AccountData buildAccountData(long hash)
	{
		AccountData data = new AccountData();
		data.accountHash = String.valueOf(hash);
		data.displayName = client.getLocalPlayer() != null ? client.getLocalPlayer().getName() : null;
		data.isMember = client.getWorldType().contains(WorldType.MEMBERS);
		data.updatedAt = System.currentTimeMillis();

		data.inventory = parseContainer(client.getItemContainer(InventoryID.INVENTORY));
		data.equipment = parseContainer(client.getItemContainer(InventoryID.EQUIPMENT));
		data.bank = new HashMap<>(savedBank);
		data.geCollectionBox = new HashMap<>(savedGeCollectionBox);
		data.bondPouch = new HashMap<>(savedBondPouch);

		data.offers = new ArrayList<>();
		GrandExchangeOffer[] offers = client.getGrandExchangeOffers();
		if (offers != null)
		{
			for (int i = 0; i < offers.length; i++)
			{
				data.offers.add(buildOfferData(i, offers[i]));
			}
		}

		return data;
	}

	private OfferData buildOfferData(int slot, GrandExchangeOffer offer)
	{
		OfferData od = new OfferData();
		od.slot = slot;
		if (offer == null || offer.getState() == GrandExchangeOfferState.EMPTY)
		{
			od.state = "EMPTY";
			return od;
		}
		od.itemId = offer.getItemId();
		od.quantity = offer.getTotalQuantity();
		od.quantityTraded = offer.getQuantitySold();
		od.price = offer.getPrice();
		od.spent = offer.getSpent();
		od.state = offer.getState().name();
		od.isBuy = od.state.contains("BUY");
		try
		{
			od.itemName = itemManager.getItemComposition(offer.getItemId()).getName();
		}
		catch (Exception e)
		{
			od.itemName = "";
		}
		return od;
	}

	private static boolean isGeCollectId(int id)
	{
		for (int collectId : GE_COLLECT_IDS)
		{
			if (id == collectId) return true;
		}
		return false;
	}

	private void updateSavedGeCollectionBox()
	{
		Map<String, Integer> combined = new HashMap<>();
		for (int id : GE_COLLECT_IDS)
		{
			parseContainer(client.getItemContainer(id)).forEach((k, v) -> combined.merge(k, v, Integer::sum));
		}
		savedGeCollectionBox = combined;
	}

	private Map<String, Integer> parseContainer(ItemContainer container)
	{
		Map<String, Integer> result = new HashMap<>();
		if (container == null)
		{
			return result;
		}
		for (Item item : container.getItems())
		{
			if (item.getId() == -1 || item.getQuantity() <= 0)
			{
				continue;
			}
			if (itemManager.getItemComposition(item.getId()).getPlaceholderTemplateId() > 0)
			{
				continue;
			}
			int id = itemManager.canonicalize(item.getId());
			String key = String.valueOf(id);
			result.merge(key, item.getQuantity(), Integer::sum);
		}
		return result;
	}

}
