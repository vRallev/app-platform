//
//  RecipesIosApp.swift
//  recipesIosApp
//
//  Created by Wang, Jessalyn on 11/10/25.
//

import SwiftUI
import RecipesApp

class AppDelegate: NSObject, UIApplicationDelegate {
    private(set) var recipes: IosRecipes!

    func application(_ application: UIApplication, didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        recipes = IosRecipes(application: application)
        return true
    }
}

@main
struct recipesIosApp: App {
    
    @UIApplicationDelegateAdaptor(AppDelegate.self) var appDelegate
    
    var body: some Scene {
        WindowGroup {
            ContentView(appDelegate: appDelegate)
        }
    }
}
