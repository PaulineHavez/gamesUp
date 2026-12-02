# GamesUP — Business Needs

## Preamble

No formal specification document (*cahier des charges*) was provided for the GamesUP project. This document therefore serves as the reference documentation describing all the business needs identified for the application. It is intended to guide design, development and testing, and should be kept up to date as needs evolve.

## 1. Project Overview

GamesUP is a game catalogue application. **The scope of this project is limited to the backend**: it exposes a REST API and does not include any frontend (user interface). Its purpose is to:

- provide access to a catalogue of games;
- register users;
- record users' purchases.

The application is complemented by a recommendation system, exposed as a separate backend API, aimed at increasing sales by suggesting relevant games to customers.

## 2. Roles and Permissions

A role-based access control system must be implemented. Two roles are defined:

- **`CLIENT`**: a registered customer who browses, reviews, purchases and wishlists games.
- **`ADMIN`**: an administrator who has all client capabilities plus management rights.

### 2.1 Client Features

A client can:

- **CL-01 – Sign up**: create an account on the platform.
- **CL-02 – Log in**: authenticate to access the platform's features.
- **CL-03 – Update personal information**: edit their own personal data (profile).
- **CL-04 – Browse games**: access the lists of games in the catalogue.
- **CL-05 – Post a review**: post a review on a game.
- **CL-06 – Purchase a game**: buy one or more games.
- **CL-07 – Manage a wishlist**: create and maintain a wishlist of games.

### 2.2 Admin Features

An admin can do everything a client can do, and additionally:

- **AD-01 – Manage games**: add, update and delete a game, including the information that depends on it (notably the stock / inventory).
- **AD-02 – List clients**: retrieve the list of clients.
- **AD-03 – Delete a user**: delete a user account.
- **AD-04 – List orders**: retrieve the list of orders (purchases).

### 2.3 Permissions Summary

| Feature                         | Client | Admin |
|---------------------------------|:------:|:-----:|
| Sign up / Log in                |   ✅   |  ✅   |
| Update own personal information |   ✅   |  ✅   |
| Browse games                    |   ✅   |  ✅   |
| Post a review                   |   ✅   |  ✅   |
| Purchase a game                 |   ✅   |  ✅   |
| Manage own wishlist             |   ✅   |  ✅   |
| Add / update / delete a game    |   ❌   |  ✅   |
| Manage stock                    |   ❌   |  ✅   |
| List clients                    |   ❌   |  ✅   |
| Delete a user                   |   ❌   |  ✅   |
| List orders                     |   ❌   |  ✅   |

## 3. Recommendation System

### 3.1 Objective

A recommendation system has been identified as a need. Its goal is to **optimise sales** by providing customers with relevant purchase recommendations.

### 3.2 Expected Capabilities

One or more algorithms will be implemented to build one or more machine learning models able to:

- **RE-01 – Similar games**: based on a game's characteristics, recommend similar games to users (content-based approach).
- **RE-02 – Profile-based recommendations**: recommend games according to the user's profile (e.g. purchases, reviews, wishlist).

## 4. Non-Functional Requirements

### 4.1 Security

GamesUP must meet the standard security expectations of a modern application, including:

- stateless, token-based authentication (e.g. JWT): no server-side session; tokens are signed, have a limited lifetime and are sent in the `Authorization` header;
- role-based authorisation enforced on every protected feature (server side);
- secure storage of passwords (strong hashing, never stored in plain text);
- validation of all incoming request data and protection against injection attacks (e.g. SQL injection, through parameterised queries / JPA);
- encrypted communications (HTTPS);
- no exposure of sensitive data in API responses, logs or error messages.

### 4.2 GDPR Compliance

As the application processes personal data, it must comply with the General Data Protection Regulation (GDPR), including:

- **Data minimisation**: collect only the personal data strictly necessary for the service;
- **Purpose limitation**: use personal data only for the stated purposes (account management, purchases, recommendations);
- **Users' rights**: allow users to access, rectify and delete their personal data;
- **Transparency**: inform users about how their data is used, in particular for recommendations;
- **Data security**: protect personal data against unauthorised access, loss or disclosure;
- **Retention**: define and apply retention periods for personal data.
