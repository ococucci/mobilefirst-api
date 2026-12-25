package com.orderfirst.api.model;

/**
 * Scoring du client transmis au catalogue, pour ne proposer que les offres qu'il peut prendre. Le score de
 * l'application (vert, orange, rouge) correspond à GREEN, ORANGE et RED ; WHITE et BLACK ne sont pas produits par
 * l'application.
 */
public enum Scoring { WHITE, GREEN, ORANGE, RED, BLACK }
