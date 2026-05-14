package com.wealthevaluator;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class WealthEvaluatorPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(WealthEvaluatorPlugin.class);
		RuneLite.main(args);
	}
}
