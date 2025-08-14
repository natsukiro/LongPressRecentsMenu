# LongPressRecentsMenu

## Description

Ce module Xposed pour Android réintroduit la fonctionnalité du bouton "Menu" en permettant de déclencher l'action "Menu" via un appui long sur le bouton des applications récentes. C'est particulièrement utile sur les versions récentes d'Android où le bouton menu physique ou capacitif a disparu.

## Fonctionnalités

*   Détecte un appui long sur le bouton des applications récentes (physique ou virtuel).
*   Injecte un événement "appui sur le bouton Menu" (`KEYCODE_MENU`) dans le système.
*   Le simple appui sur le bouton des applications récentes conserve son comportement normal.

## Prérequis

*   **Android** : Version 8.0 (Oreo, SDK 26) ou plus récente.
*   **Framework Xposed** : Version 93 ou plus récente (compatible LSPosed, EdXposed, etc.).
*   Un appareil Android rooté avec un framework Xposed fonctionnel.

## Installation

1.  Téléchargez le fichier APK depuis la section "Releases".
2.  Installez l'APK sur votre appareil.
3.  Activez le module dans votre gestionnaire Xposed (par exemple, LSPosed).
4.  Redémarrez votre appareil pour que les changements prennent effet.

## Comment ça marche ?

Le module utilise le framework Xposed pour "hooker" (intercepter) les événements d'appui sur les touches au niveau du système (`PhoneWindowManager`) et de l'interface utilisateur (`SystemUI`).

1.  Il écoute spécifiquement les événements liés à la touche `KEYCODE_APP_SWITCH`.
2.  Lors d'un appui long, il supprime l'action par défaut et injecte à la place un couple d'événements `ACTION_DOWN` et `ACTION_UP` pour la touche `KEYCODE_MENU`.
3.  Si l'appui est court, l'événement est transmis normalement au système, ce qui ouvre la liste des applications récentes comme d'habitude.

## Compatibilité

Le module a été conçu pour être compatible avec :
*   Les versions AOSP (Android Open Source Project) d'Android.
*   Les surcouches constructeur basées sur AOSP, notamment OxygenOS/ColorOS (Oppo/OnePlus).

---
*Ce README a été généré par Kilo Code.*